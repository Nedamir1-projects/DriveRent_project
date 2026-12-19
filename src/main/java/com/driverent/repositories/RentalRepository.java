// Указываем пакет репозиториев доступа к базе данных
package com.driverent.repositories;

// Импортируем класс конфигурации базы данных
import com.driverent.config.DatabaseConfig;
// Импортируем модель аренды
import com.driverent.models.Rental;
// Импортируем менеджер сессии для проверки прав доступа
import com.driverent.SessionManager;
// Импортируем классы JDBC
import java.sql.*;
// Импортируем коллекции Java
import java.util.*;

// =========================================================================
// Блок: Репозиторий аренд (RentalRepository)
// =========================================================================
// Класс управляет чтением, транзакционным созданием и сменой статуса аренд
public class RentalRepository {

    // -------------------------------------------------------------------------
    // Блок: Базовый SQL-запрос выборки аренд
    // -------------------------------------------------------------------------
    // Задаём базовый SELECT с объединением таблиц rentals, users и cars
    private String select = "SELECT r.*,u.username,c.brand||' '||c.model AS car_name FROM rentals r JOIN users u ON u.id=r.user_id JOIN cars c ON c.id=r.car_id";

    // =========================================================================
    // Блок: Преобразование строки ResultSet в объект Rental
    // =========================================================================
    // Читаем поля одной строки результата SQL и собираем запись Rental
    private Rental read(ResultSet r) throws SQLException {
        // Возвращаем новый объект Rental по именам столбцов
        return new Rental(
            // Идентификатор аренды
            r.getInt("id"),
            // Идентификатор пользователя
            r.getInt("user_id"),
            // Идентификатор автомобиля
            r.getInt("car_id"),
            // Имя пользователя из таблицы users
            r.getString("username"),
            // Полное название автомобиля из таблицы cars
            r.getString("car_name"),
            // Дата начала аренды
            r.getString("start_date"),
            // Дата окончания аренды
            r.getString("end_date"),
            // Итоговая стоимость аренды
            r.getDouble("total_price"),
            // Текущий статус аренды
            r.getString("status")
        );
    }

    // =========================================================================
    // Блок: Получение списков аренд (для пользователя и всех)
    // =========================================================================
    // Возвращаем аренды конкретного пользователя с проверкой прав доступа
    public List<Rental> forUser(int id) throws SQLException {
        // Разрешаем доступ только администратору или самому владельцу этих аренд
        if (!SessionManager.hasRole("ADMIN") && (!SessionManager.isLoggedIn() || SessionManager.getUser().id() != id)) {
            throw new SQLException("You may only view your own rentals.");
        }
        // Выполняем выборку аренд пользователя в обратном порядке по id
        return query(select + " WHERE r.user_id=? ORDER BY r.id DESC", id);
    }

    // Возвращаем все аренды в системе (только для администратора)
    public List<Rental> all() throws SQLException {
        // Проверяем, что у текущего пользователя есть роль ADMIN
        if (!SessionManager.hasRole("ADMIN")) {
            throw new SQLException("Administrator access is required.");
        }
        // Выполняем выборку всех аренд в обратном порядке по id
        return query(select + " ORDER BY r.id DESC", null);
    }

    // Вспомогательный метод выполнения SELECT-запроса с опциональным параметром user_id
    private List<Rental> query(String q, Integer id) throws SQLException {
        // Создаём результирующий список аренд
        List<Rental> a = new ArrayList<>();
        // Открываем соединение и подготавливаем запрос
        try (Connection c = DatabaseConfig.connect(); PreparedStatement p = c.prepareStatement(q)) {
            // Если передан идентификатор пользователя, подставляем его в первый параметр
            if (id != null) {
                p.setInt(1, id);
            }
            // Выполняем запрос и считываем все строки результата
            try (ResultSet r = p.executeQuery()) {
                // Преобразуем каждую строку в Rental и добавляем в список
                while (r.next()) {
                    a.add(read(r));
                }
            }
        }
        // Возвращаем собранный список аренд
        return a;
    }

    // =========================================================================
    // Блок: Создание новой аренды (с проверкой дат, цены и пересечений)
    // =========================================================================
    // Создаём новую аренду в рамках транзакции с блокировкой строки автомобиля
    public void create(int uid, int cid, String start, String end, double total) throws SQLException {
        // Проверяем, что пользователь вошёл и создаёт аренду для себя (либо он администратор)
        if (!SessionManager.isLoggedIn() || (!SessionManager.hasRole("ADMIN") && SessionManager.getUser().id() != uid)) {
            throw new SQLException("You may only create a reservation for your account.");
        }
        // Объявляем переменные для разобранных дат начала и окончания аренды
        java.time.LocalDate from, to;
        // Пытаемся преобразовать строковые даты в объекты LocalDate
        try {
            // Разбираем дату начала аренды
            from = java.time.LocalDate.parse(start);
            // Разбираем дату окончания аренды
            to = java.time.LocalDate.parse(end);
        } catch (Exception e) {
            // Если формат дат неверен, выбрасываем SQLException
            throw new SQLException("Rental dates are invalid.", e);
        }
        // Проверяем, что дата окончания позже даты начала и начало не в прошлом
        if (!to.isAfter(from) || from.isBefore(java.time.LocalDate.now())) {
            throw new SQLException("Rental dates are invalid.");
        }
        // Открываем соединение с БД и начинаем ручное управление транзакцией
        try (Connection c = DatabaseConfig.connect()) {
            // Отключаем автокоммит для атомарного выполнения всех проверок и вставки
            c.setAutoCommit(false);
            // Выполняем транзакционные проверки и запись аренды
            try {
                // Ставим блокировку записи на строку автомобиля до проверки пересечений,
                // чтобы две параллельные транзакции не прошли проверку одновременно
                try (PreparedStatement lock = c.prepareStatement("UPDATE cars SET status=status WHERE id=?")) {
                    // Указываем идентификатор бронируемого автомобиля
                    lock.setInt(1, cid);
                    // Если ни одна строка не обновлена, автомобиля больше не существует
                    if (lock.executeUpdate() == 0) {
                        throw new SQLException("This car is no longer available.");
                    }
                }
                // Объявляем переменную для суточной стоимости аренды автомобиля
                double daily;
                // Запрашиваем текущий статус и цену автомобиля из базы
                try (PreparedStatement available = c.prepareStatement("SELECT status,price_per_day FROM cars WHERE id=?")) {
                    // Указываем идентификатор автомобиля
                    available.setInt(1, cid);
                    // Выполняем запрос проверки доступности
                    try (ResultSet r = available.executeQuery()) {
                        // Если машина не найдена или её статус не AVAILABLE, прерываем операцию
                        if (!r.next() || !"AVAILABLE".equals(r.getString(1))) {
                            throw new SQLException("This car is no longer available.");
                        }
                        // Считываем суточную стоимость из второй колонки результата
                        daily = r.getDouble(2);
                    }
                }
                // Проверяем наличие пересекающихся активных, ожидающих или приостановленных аренд
                try (PreparedStatement conflict = c.prepareStatement("SELECT 1 FROM rentals WHERE car_id=? AND status IN ('PENDING','ACTIVE','PAUSED') AND start_date < ? AND end_date > ? LIMIT 1")) {
                    // Передаём идентификатор автомобиля
                    conflict.setInt(1, cid);
                    // Передаём дату окончания новой аренды для проверки пересечения
                    conflict.setString(2, end.toString());
                    // Передаём дату начала новой аренды для проверки пересечения
                    conflict.setString(3, start.toString());
                    // Выполняем проверку пересечения дат
                    try (ResultSet r = conflict.executeQuery()) {
                        // Если найдено пересечение, сообщаем что машина уже занята на эти даты
                        if (r.next()) {
                            throw new SQLException("This car is already reserved for some of those dates.");
                        }
                    }
                }
                // Рассчитываем ожидаемую стоимость аренды на основе числа дней и суточной цены
                double expected = java.time.temporal.ChronoUnit.DAYS.between(from, to) * daily;
                // Проверяем, что переданная сумма корректна и совпадает с расчётной с точностью до копейки
                if (!Double.isFinite(total) || Math.abs(expected - total) > 0.01) {
                    throw new SQLException("Rental total does not match the car rate and dates.");
                }
                // Вставляем новую запись аренды в таблицу rentals со статусом ACTIVE
                try (PreparedStatement p = c.prepareStatement("INSERT INTO rentals(user_id,car_id,start_date,end_date,total_price,status,created_at) VALUES(?,?,?,?,?,'ACTIVE',?)")) {
                    // Задаём id пользователя
                    p.setInt(1, uid);
                    // Задаём id автомобиля
                    p.setInt(2, cid);
                    // Задаём дату начала аренды
                    p.setString(3, from.toString());
                    // Задаём дату окончания аренды
                    p.setString(4, to.toString());
                    // Задаём проверенную итоговую стоимость
                    p.setDouble(5, expected);
                    // Задаём текущие дату и время создания записи
                    p.setString(6, java.time.LocalDateTime.now().toString());
                    // Выполняем вставку записи аренды
                    p.executeUpdate();
                }
                // Фиксируем транзакцию после успешного выполнения всех шагов
                c.commit();
            } catch (SQLException e) {
                // В случае любой SQL-ошибки откатываем транзакцию
                c.rollback();
                // Пробрасываем исходное исключение вызывающему коду
                throw e;
            }
        }
    }

    // =========================================================================
    // Блок: Изменение статуса существующей аренды
    // =========================================================================
    // Обновляем статус аренды с учётом роли (администратор или владелец) и допустимых переходов
    public void setStatus(int rentalId, int actorId, boolean admin, String status) throws SQLException {
        // Сверяем переданный флаг admin с фактической ролью текущей сессии
        if (admin != SessionManager.hasRole("ADMIN")) {
            throw new SQLException("Role check failed.");
        }
        // Проверяем допустимость нового статуса в зависимости от роли
        if (admin) {
            // Администратор может установить любой из пяти поддерживаемых статусов
            if (!Set.of("ACTIVE", "PAUSED", "COMPLETED", "CANCELLED", "PENDING").contains(status)) {
                throw new SQLException("Unsupported rental status.");
            }
        } else {
            // Обычный пользователь может изменять только собственные аренды
            if (!SessionManager.isLoggedIn() || SessionManager.getUser().id() != actorId) {
                throw new SQLException("You may only change your own rentals.");
            }
            // Пользователю разрешены только переходы в ACTIVE, PAUSED или CANCELLED
            if (!Set.of("ACTIVE", "PAUSED", "CANCELLED").contains(status)) {
                throw new SQLException("Unsupported rental action.");
            }
        }
        // Формируем SQL-запрос: для админа прямой UPDATE, для клиента — с проверкой владельца и переходов
        String q = admin
            ? "UPDATE rentals SET status=? WHERE id=?"
            : "UPDATE rentals SET status=? WHERE id=? AND user_id=? AND ((?='PAUSED' AND status='ACTIVE') OR (?='ACTIVE' AND status='PAUSED') OR (?='CANCELLED' AND status IN ('PENDING','ACTIVE','PAUSED')))";
        // Открываем соединение и выполняем обновление статуса аренды
        try (Connection c = DatabaseConfig.connect(); PreparedStatement p = c.prepareStatement(q)) {
            // Заполняем параметры запроса в зависимости от роли
            if (admin) {
                // Устанавливаем новый статус
                p.setString(1, status);
                // Устанавливаем идентификатор аренды
                p.setInt(2, rentalId);
            } else {
                // Устанавливаем новый статус
                p.setString(1, status);
                // Устанавливаем идентификатор аренды
                p.setInt(2, rentalId);
                // Устанавливаем идентификатор владельца аренды
                p.setInt(3, actorId);
                // Передаём целевой статус для проверки перехода ACTIVE -> PAUSED
                p.setString(4, status);
                // Передаём целевой статус для проверки перехода PAUSED -> ACTIVE
                p.setString(5, status);
                // Передаём целевой статус для проверки перехода в CANCELLED
                p.setString(6, status);
            }
            // Если ни одна запись не обновилась, значит переход запрещён или нет прав
            if (p.executeUpdate() == 0) {
                throw new SQLException("Rental could not be changed. Check its status and permissions.");
            }
        }
    }
}
