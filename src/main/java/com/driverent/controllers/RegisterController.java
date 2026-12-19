// Указываем пакет контроллеров JavaFX
package com.driverent.controllers;

// Импортируем главный класс приложения для переключения экранов
import com.driverent.Main;
// Импортируем репозиторий пользователей для сохранения нового аккаунта
import com.driverent.repositories.UserRepository;
// Импортируем утилиту проверки корректности email
import com.driverent.utils.ValidationUtil;
// Импортируем аннотацию @FXML
import javafx.fxml.FXML;
// Импортируем элементы управления JavaFX (TextField, PasswordField, Label, Alert)
import javafx.scene.control.*;

// =========================================================================
// Блок: Контроллер экрана регистрации пользователя (RegisterController)
// =========================================================================
// Проверяет введённые данные формы, создаёт нового пользователя и возвращает ко входу
public class RegisterController {

    // =========================================================================
    // Блок: FXML-поля формы регистрации и репозиторий пользователей
    // =========================================================================
    // Привязываем текстовые поля имени пользователя и электронной почты
    @FXML
    private TextField username, email;

    // Привязываем поля ввода пароля и подтверждения пароля
    @FXML
    private PasswordField password, confirm;

    // Привязываем метку для отображения ошибок валидации или регистрации
    @FXML
    private Label message;

    // Создаём экземпляр репозитория пользователей
    private final UserRepository users = new UserRepository();

    // =========================================================================
    // Блок: Валидация и регистрация новой учётной записи
    // =========================================================================
    // Обработчик нажатия на кнопку "Create account"
    @FXML
    private void register() {
        // Считываем и очищаем от лишних пробелов имя пользователя и email
        String n = username.getText().trim(), e = email.getText().trim();
        // Проверяем, что все четыре поля формы заполнены
        if (n.isBlank() || e.isBlank() || password.getText().isBlank() || confirm.getText().isBlank()) {
            // Выводим сообщение о необходимости заполнить все поля
            message.setText("Please complete every field.");
            // Прерываем регистрацию
            return;
        }
        // Проверяем корректность формата адреса электронной почты
        if (!ValidationUtil.validEmail(e)) {
            // Выводим ошибку формата email
            message.setText("Enter a valid email address.");
            // Прерываем регистрацию
            return;
        }
        // Проверяем минимальную длину пароля (не менее 8 символов)
        if (password.getText().length() < 8) {
            // Выводим требование к длине пароля
            message.setText("Password must contain at least 8 characters.");
            // Прерываем регистрацию
            return;
        }
        // Проверяем совпадение пароля и поля его подтверждения
        if (!password.getText().equals(confirm.getText())) {
            // Выводим сообщение о несовпадении паролей
            message.setText("Passwords do not match.");
            // Прерываем регистрацию
            return;
        }
        // Пытаемся сохранить нового пользователя в базе данных
        try {
            // Регистрируем пользователя с ролью USER через UserRepository
            users.register(n, e, password.getText().toCharArray());
            // Показываем уведомление об успешном создании учётной записи
            new Alert(Alert.AlertType.INFORMATION, "Account created. You can sign in now.").showAndWait();
            // Переходим обратно на экран авторизации login.fxml
            Main.showFXML("login.fxml");
        } catch (Exception ex) {
            // Если нарушено ограничение UNIQUE в БД — сообщаем, что логин или email уже заняты
            message.setText(
                ex.getMessage() != null && ex.getMessage().contains("UNIQUE")
                    ? "That username or email is already registered."
                    : "Registration failed: " + ex.getMessage()
            );
        }
    }

    // =========================================================================
    // Блок: Возврат на экран входа
    // =========================================================================
    // Обработчик ссылки "Sign in" для возврата к авторизации
    @FXML
    private void back() {
        // Переключаем сцену обратно на login.fxml
        Main.showFXML("login.fxml");
    }
}
