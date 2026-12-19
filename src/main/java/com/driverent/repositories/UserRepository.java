// Указываем пакет репозиториев доступа к базе данных
package com.driverent.repositories;

// Импортируем класс конфигурации подключения к БД
import com.driverent.config.DatabaseConfig;
// Импортируем модель пользователя
import com.driverent.models.User;
// Импортируем утилиту хеширования и проверки паролей
import com.driverent.utils.PasswordUtil;
// Импортируем менеджер текущей сессии
import com.driverent.SessionManager;
// Импортируем утилиту валидации электронной почты
import com.driverent.utils.ValidationUtil;
// Импортируем классы JDBC
import java.sql.*;
// Импортируем коллекции Java
import java.util.*;
// Импортируем кодировщик/декодировщик Base64 для хранения хеша и соли
import java.util.Base64;

// =========================================================================
// Блок: Репозиторий пользователей (UserRepository)
// =========================================================================
// Класс отвечает за аутентификацию, регистрацию, поиск пользователей и смену пароля
public class UserRepository {

    // =========================================================================
    // Блок: Аутентификация пользователя (вход в систему)
    // =========================================================================
    // Проверяем логин или email вместе с паролем и возвращаем User при успехе
    public User authenticate(String identity, char[] password) throws SQLException {
        // Готовим SQL-запрос поиска пользователя по имени или адресу email
        String q = "SELECT id,username,email,role,created_at,password_hash,password_salt FROM users WHERE username=? OR email=?";
        // Открываем соединение и подготавливаем запрос
        try (Connection c = DatabaseConfig.connect(); PreparedStatement p = c.prepareStatement(q)) {
            // Подставляем введённый идентификатор в условие проверки username
            p.setString(1, identity);
            // Подставляем введённый идентификатор в условие проверки email
            p.setString(2, identity);
            // Выполняем запрос и анализируем найденную запись
            try (ResultSet r = p.executeQuery()) {
                // Если пользователь не найден, возвращаем null
                if (!r.next()) {
                    return null;
                }
                // Декодируем хеш и соль из Base64 и сверяем их с введённым паролем
                boolean ok = PasswordUtil.verify(
                    password,
                    Base64.getDecoder().decode(r.getString(6)),
                    Base64.getDecoder().decode(r.getString(7))
                );
                // При верном пароле возвращаем объект User, иначе возвращаем null
                return ok
                    ? new User(r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5))
                    : null;
            }
        }
    }

    // =========================================================================
    // Блок: Регистрация нового пользователя
    // =========================================================================
    // Валидируем данные, хешируем пароль и добавляем нового клиента в базу данных
    public void register(String username, String email, char[] password) throws SQLException {
        // Проверяем непустой логин, валидный email и длину пароля не менее 8 символов
        if (username == null || username.isBlank()
            || email == null || !ValidationUtil.validEmail(email)
            || password == null || password.length < 8) {
            // Если проверка не пройдена, выбрасываем исключение с пояснением
            throw new SQLException("Username, valid email, and a password of at least 8 characters are required.");
        }
        // Генерируем соль и вычисляем хеш пароля
        byte[][] h = PasswordUtil.hash(password);
        // Открываем соединение и вставляем нового пользователя с ролью USER
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement p = c.prepareStatement("INSERT INTO users(username,email,password_hash,password_salt,role,created_at) VALUES(?,?,?,?,?,?)")) {
            // Записываем имя пользователя без лишних пробелов по краям
            p.setString(1, username.trim());
            // Записываем email без лишних пробелов по краям
            p.setString(2, email.trim());
            // Сохраняем хеш пароля в кодировке Base64
            p.setString(3, Base64.getEncoder().encodeToString(h[0]));
            // Сохраняем соль пароля в кодировке Base64
            p.setString(4, Base64.getEncoder().encodeToString(h[1]));
            // Устанавливаем стандартную роль обычного клиента USER
            p.setString(5, "USER");
            // Записываем текущие дату и время регистрации
            p.setString(6, java.time.LocalDateTime.now().toString());
            // Выполняем вставку записи в таблицу users
            p.executeUpdate();
        }
    }

    // =========================================================================
    // Блок: Поиск и получение списка всех пользователей
    // =========================================================================
    // Возвращаем список пользователей, соответствующих строке поиска (только для администратора)
    public List<User> all(String search) throws SQLException {
        // Проверяем, что текущий пользователь имеет роль ADMIN
        if (!SessionManager.hasRole("ADMIN")) {
            throw new SQLException("Administrator access is required.");
        }
        // Создаём результирующий список пользователей
        List<User> out = new ArrayList<>();
        // Открываем соединение и выполняем поиск по логину и email
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement p = c.prepareStatement("SELECT id,username,email,role,created_at FROM users WHERE username LIKE ? OR email LIKE ? ORDER BY id")) {
            // Задаём шаблон поиска по имени пользователя
            p.setString(1, "%" + search + "%");
            // Задаём шаблон поиска по электронной почте
            p.setString(2, "%" + search + "%");
            // Выполняем запрос и собираем пользователей в список
            try (ResultSet r = p.executeQuery()) {
                // Преобразуем каждую строку результата в объект User
                while (r.next()) {
                    out.add(new User(r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5)));
                }
            }
        }
        // Возвращаем найденных пользователей
        return out;
    }

    // =========================================================================
    // Блок: Смена пароля пользователя
    // =========================================================================
    // Обновляем хеш и соль пароля указанного пользователя после проверки прав
    public void changePassword(int id, char[] pass) throws SQLException {
        // Разрешаем менять пароль только администратору или самому пользователю
        if (!SessionManager.hasRole("ADMIN") && (!SessionManager.isLoggedIn() || SessionManager.getUser().id() != id)) {
            throw new SQLException("You may only change your own password.");
        }
        // Проверяем, что новый пароль содержит минимум 8 символов
        if (pass == null || pass.length < 8) {
            throw new SQLException("Password must contain at least 8 characters.");
        }
        // Вычисляем новый хеш и новую случайную соль для пароля
        byte[][] h = PasswordUtil.hash(pass);
        // Открываем соединение и обновляем хеш и соль в таблице users
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement p = c.prepareStatement("UPDATE users SET password_hash=?,password_salt=? WHERE id=?")) {
            // Записываем новый хеш пароля в формате Base64
            p.setString(1, Base64.getEncoder().encodeToString(h[0]));
            // Записываем новую соль пароля в формате Base64
            p.setString(2, Base64.getEncoder().encodeToString(h[1]));
            // Указываем идентификатор пользователя
            p.setInt(3, id);
            // Выполняем обновление записи в базе данных
            p.executeUpdate();
        }
    }
}
