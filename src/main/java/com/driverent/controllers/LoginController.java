// Указываем пакет контроллеров JavaFX
package com.driverent.controllers;

// Импортируем главный класс приложения для навигации между экранами
import com.driverent.Main;
// Импортируем менеджер текущей сессии
import com.driverent.SessionManager;
// Импортируем модель пользователя
import com.driverent.models.User;
// Импортируем репозиторий пользователей для проверки учётных данных
import com.driverent.repositories.UserRepository;
// Импортируем аннотацию @FXML
import javafx.fxml.FXML;
// Импортируем элементы управления JavaFX (TextField, PasswordField, Label, TextInputDialog)
import javafx.scene.control.*;

// =========================================================================
// Блок: Контроллер экрана входа в систему (LoginController)
// =========================================================================
// Обрабатывает авторизацию пользователя, смену временного пароля админа и переход к регистрации
public class LoginController {

    // =========================================================================
    // Блок: FXML-поля формы входа и репозиторий пользователей
    // =========================================================================
    // Привязываем поле ввода имени пользователя или email
    @FXML
    private TextField identity;

    // Привязываем поле ввода пароля
    @FXML
    private PasswordField password;

    // Привязываем метку для отображения сообщений об ошибках входа
    @FXML
    private Label message;

    // Создаём экземпляр репозитория пользователей
    private final UserRepository users = new UserRepository();

    // =========================================================================
    // Блок: Аутентификация пользователя при нажатии кнопки входа
    // =========================================================================
    // Проверяем логин и пароль, открываем сессию и переходим на панель управления
    @FXML
    private void login() {
        // Пытаемся аутентифицировать пользователя по введённым данным
        try {
            // Ищем пользователя и сверяем хеш пароля в базе данных
            User u = users.authenticate(identity.getText().trim(), password.getText().toCharArray());
            // Если учётные данные не подошли, выводим сообщение об ошибке и выходим
            if (u == null) {
                message.setText("Those sign-in details did not match.");
                return;
            }
            // Сохраняем авторизованного пользователя в текущей сессии
            SessionManager.login(u);
            // Если это администратор с временным паролем по умолчанию, предлагаем сменить пароль
            if (u.role().equals("ADMIN") && password.getText().equals("ChangeMe123!")) {
                // Создаём диалоговое окно ввода нового пароля
                TextInputDialog d = new TextInputDialog();
                // Устанавливаем заголовок окна
                d.setTitle("Update temporary password");
                // Устанавливаем поясняющую шапку диалога
                d.setHeaderText("Set a new administrator password");
                // Устанавливаем подпись к полю ввода
                d.setContentText("New password (8+ characters):");
                // Показываем диалог и обрабатываем введённое значение
                d.showAndWait().ifPresent(s -> {
                    // Если новый пароль содержит минимум 8 символов, обновляем его в БД
                    if (s.length() >= 8) {
                        try {
                            // Сохраняем новый пароль администратора
                            users.changePassword(u.id(), s.toCharArray());
                        } catch (Exception ex) {
                            // Показываем ошибку, если смена пароля не удалась
                            message.setText("Password update failed: " + ex.getMessage());
                        }
                    }
                });
            }
            // Открываем панель управления согласно роли пользователя
            Main.goDashboard();
        } catch (Exception e) {
            // Отображаем сообщение при системной ошибке входа
            message.setText("Sign in failed: " + e.getMessage());
        }
    }

    // =========================================================================
    // Блок: Переход на экран регистрации
    // =========================================================================
    // Обработчик ссылки "Create one"
    @FXML
    private void register() {
        // Переключаем экран на форму регистрации register.fxml
        Main.showFXML("register.fxml");
    }
}
