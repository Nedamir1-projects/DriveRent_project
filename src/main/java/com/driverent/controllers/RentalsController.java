// Указываем пакет контроллеров JavaFX
package com.driverent.controllers;

// Импортируем менеджер сессии для получения идентификатора администратора
import com.driverent.SessionManager;
// Импортируем модель аренды
import com.driverent.models.Rental;
// Импортируем репозиторий аренд
import com.driverent.repositories.RentalRepository;
// Импортируем утилиту создания наблюдаемых списков
import javafx.collections.FXCollections;
// Импортируем аннотацию @FXML
import javafx.fxml.FXML;
// Импортируем элементы управления JavaFX (ListView, Alert)
import javafx.scene.control.*;

// =========================================================================
// Блок: Контроллер управления всеми арендами для администратора (RentalsController)
// =========================================================================
// Отображает все бронирования системы и позволяет активировать, завершать и отменять их
public class RentalsController {

    // =========================================================================
    // Блок: FXML-элемент списка аренд
    // =========================================================================
    // Привязываем компонент списка всех аренд из rentals.fxml
    @FXML
    private ListView<Rental> rentals;

    // =========================================================================
    // Блок: Инициализация и загрузка списка аренд
    // =========================================================================
    // Настраиваем отображение ячеек аренды с именем пользователя и загружаем записи
    @FXML
    private void initialize() {
        // Назначаем фабрику ячеек с показом имени клиента (showUser = true)
        rentals.setCellFactory(v -> Ui.rentalCell(true));
        // Устанавливаем заглушку при отсутствии аренд в базе
        rentals.setPlaceholder(Ui.empty("No rentals have been made yet."));
        // Загружаем полный список аренд
        reload();
    }

    // Загружаем все аренды из базы данных в ListView
    private void reload() {
        // Пытаемся получить все записи через RentalRepository
        try {
            // Заполняем список актуальными данными из БД
            rentals.setItems(FXCollections.observableArrayList(new RentalRepository().all()));
        } catch (Exception e) {
            // При ошибке показываем диалог уведомления
            alert(e);
        }
    }

    // =========================================================================
    // Блок: Управление статусами аренд (активация, завершение, отмена)
    // =========================================================================
    // Обработчик кнопки Mark active: переводим выбранную аренду в статус ACTIVE
    @FXML
    private void activate() {
        // Вызываем обновление статуса на ACTIVE
        update("ACTIVE");
    }

    // Обработчик кнопки Complete: переводим выбранную аренду в статус COMPLETED
    @FXML
    private void complete() {
        // Вызываем обновление статуса на COMPLETED
        update("COMPLETED");
    }

    // Обработчик кнопки Cancel pending: переводим выбранную аренду в статус CANCELLED
    @FXML
    private void cancel() {
        // Вызываем обновление статуса на CANCELLED
        update("CANCELLED");
    }

    // Обновляем статус выбранной аренды от имени администратора и перезагружаем список
    private void update(String status) {
        // Получаем выбранную в списке аренду
        Rental r = rentals.getSelectionModel().getSelectedItem();
        // Если ничего не выбрано, выходим
        if (r == null) {
            return;
        }
        // Пытаемся сохранить новый статус аренды
        try {
            // Выполняем обновление статуса с правами администратора (admin = true)
            new RentalRepository().setStatus(r.id(), SessionManager.getUser().id(), true, status);
            // Обновляем список после успешного изменения
            reload();
        } catch (Exception e) {
            // При ошибке показываем окно с описанием причины
            alert(e);
        }
    }

    // =========================================================================
    // Блок: Отображение сообщения об ошибке
    // =========================================================================
    // Показываем модальное окно ошибки при сбое загрузки или обновления аренды
    private void alert(Exception e) {
        // Создаём и отображаем диалог ошибки с текстом исключения
        new Alert(Alert.AlertType.ERROR, "Rental update failed: " + e.getMessage()).showAndWait();
    }
}
