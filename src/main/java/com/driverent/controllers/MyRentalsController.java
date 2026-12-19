// Указываем пакет контроллеров JavaFX
package com.driverent.controllers;

// Импортируем менеджер сессии для получения id текущего пользователя
import com.driverent.SessionManager;
// Импортируем модель аренды
import com.driverent.models.Rental;
// Импортируем репозиторий аренд
import com.driverent.repositories.RentalRepository;
// Импортируем утилиту создания наблюдаемых списков
import javafx.collections.FXCollections;
// Импортируем аннотацию @FXML
import javafx.fxml.FXML;
// Импортируем элементы управления JavaFX (ListView, Button, Alert)
import javafx.scene.control.*;

// =========================================================================
// Блок: Контроллер экрана личных аренд клиента (MyRentalsController)
// =========================================================================
// Показывает список аренд текущего пользователя и позволяет ставить их на паузу, возобновлять и отменять
public class MyRentalsController {

    // =========================================================================
    // Блок: Активный экземпляр контроллера и FXML-элементы
    // =========================================================================
    // Храним ссылку на текущий экземпляр контроллера для внешнего обновления списка
    private static MyRentalsController current;

    // Привязываем список аренд пользователя из my-rentals.fxml
    @FXML
    private ListView<Rental> rentals;

    // Привязываем кнопки паузы, возобновления и отмены аренды
    @FXML
    private Button pauseButton, resumeButton, cancelButton;

    // =========================================================================
    // Блок: Инициализация списка и настройка доступности кнопок
    // =========================================================================
    // Инициализируем внешний вид списка, слушатель выделения и загружаем аренды
    @FXML
    private void initialize() {
        // Сохраняем ссылку на этот контроллер как текущий активный
        current = this;
        // Назначаем фабрику ячеек аренды без отображения имени пользователя
        rentals.setCellFactory(v -> Ui.rentalCell(false));
        // Устанавливаем заглушку на случай отсутствия аренд у клиента
        rentals.setPlaceholder(Ui.empty("You have no rentals yet. Pick a car under Browse cars."));
        // При изменении выделенной аренды обновляем активность кнопок действий
        rentals.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> updateActions(b));
        // Загружаем аренды пользователя из базы данных
        reload();
    }

    // Включаем или отключаем кнопки в зависимости от статуса выбранной аренды
    private void updateActions(Rental r) {
        // Если кнопка паузы ещё не инициализирована, выходим
        if (pauseButton == null) {
            return;
        }
        // Кнопка паузы доступна только для активной аренды (ACTIVE)
        pauseButton.setDisable(r == null || !r.status().equals("ACTIVE"));
        // Кнопка возобновления доступна только для приостановленной аренды (PAUSED)
        resumeButton.setDisable(r == null || !r.status().equals("PAUSED"));
        // Кнопка отмены доступна для статусов PENDING, ACTIVE и PAUSED
        cancelButton.setDisable(
            r == null || !(r.status().equals("PENDING") || r.status().equals("ACTIVE") || r.status().equals("PAUSED"))
        );
    }

    // =========================================================================
    // Блок: Обновление и загрузка списка личных аренд
    // =========================================================================
    // Публичный метод обновления списка аренд из FXML или кода
    @FXML
    public void refresh() {
        // Повторно загружаем аренды из базы данных
        reload();
    }

    // Статический метод обновления текущего открытого экземпляра MyRentalsController
    public static void refreshCurrent() {
        // Если экран "Мои аренды" уже инициализирован, обновляем его список
        if (current != null) {
            current.reload();
        }
    }

    // Загружаем аренды текущего пользователя из БД и обновляем состояние кнопок
    private void reload() {
        // Пытаемся получить аренды пользователя из репозитория
        try {
            // Заполняем ListView арендами текущего пользователя
            rentals.setItems(FXCollections.observableArrayList(new RentalRepository().forUser(SessionManager.getUser().id())));
            // Актуализируем состояние кнопок для текущего выделенного элемента
            updateActions(rentals.getSelectionModel().getSelectedItem());
        } catch (Exception e) {
            // При ошибке загрузки показываем диалог с текстом исключения
            new Alert(Alert.AlertType.ERROR, "Could not load your rentals: " + e.getMessage()).showAndWait();
        }
    }

    // =========================================================================
    // Блок: Действия клиента над выбранной арендой (пауза, возобновление, отмена)
    // =========================================================================
    // Обработчик кнопки Pause rental: переводим аренду в статус PAUSED
    @FXML
    private void pause() {
        // Запрашиваем смену статуса на PAUSED
        change("PAUSED");
    }

    // Обработчик кнопки Resume rental: возвращаем аренду в статус ACTIVE
    @FXML
    private void resume() {
        // Запрашиваем смену статуса на ACTIVE
        change("ACTIVE");
    }

    // Обработчик кнопки Cancel rental: переводим аренду в статус CANCELLED
    @FXML
    private void cancel() {
        // Запрашиваем смену статуса на CANCELLED
        change("CANCELLED");
    }

    // Выполняем изменение статуса выбранной аренды от имени клиента и обновляем список
    private void change(String status) {
        // Получаем выбранную в списке аренду
        Rental r = rentals.getSelectionModel().getSelectedItem();
        // Если аренда не выбрана, ничего не делаем
        if (r == null) {
            return;
        }
        // Пытаемся применить новый статус в базе данных
        try {
            // Обновляем статус аренды с флагом admin = false
            new RentalRepository().setStatus(r.id(), SessionManager.getUser().id(), false, status);
            // Перезагружаем список аренд после изменения
            reload();
        } catch (Exception e) {
            // Показываем сообщение об ошибке при невозможности обновить статус
            new Alert(Alert.AlertType.ERROR, "Could not update rental: " + e.getMessage()).showAndWait();
        }
    }
}
