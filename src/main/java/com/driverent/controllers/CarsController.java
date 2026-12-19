// Указываем пакет контроллеров JavaFX
package com.driverent.controllers;

// Импортируем главный класс приложения
import com.driverent.Main;
// Импортируем менеджер сессии для проверки роли и текущего пользователя
import com.driverent.SessionManager;
// Импортируем модели данных приложения
import com.driverent.models.*;
// Импортируем репозитории автомобилей и аренд
import com.driverent.repositories.*;
// Импортируем сервис фильтрации автомобилей
import com.driverent.services.CarService;
// Импортируем утилиту создания наблюдаемых списков JavaFX
import javafx.collections.FXCollections;
// Импортируем аннотацию @FXML
import javafx.fxml.FXML;
// Импортируем элементы управления JavaFX
import javafx.scene.control.*;
// Импортируем компонент ImageView
import javafx.scene.image.ImageView;
// Импортируем контейнеры компоновки
import javafx.scene.layout.*;
// Импортируем классы окон и модальности (Stage, Modality)
import javafx.stage.*;
// Импортируем загрузчик FXML-разметки
import javafx.fxml.FXMLLoader;
// Импортируем классы даты и времени
import java.time.*;

// =========================================================================
// Блок: Контроллер экрана каталога и управления автопарком (CarsController)
// =========================================================================
// Отвечает за поиск, фильтрацию, просмотр деталей, аренду и CRUD-операции над автомобилями
public class CarsController {

    // =========================================================================
    // Блок: FXML-элементы и зависимости репозиториев/сервисов
    // =========================================================================
    // Привязываем список отображения автомобилей из cars.fxml
    @FXML
    private ListView<Car> carList;

    // Привязываем текстовые поля поиска и границ цены за день
    @FXML
    private TextField search, minPrice, maxPrice;

    // Привязываем выпадающий список выбора категории
    @FXML
    private ComboBox<String> category;

    // Привязываем кнопки добавления, редактирования, удаления, аренды и просмотра деталей
    @FXML
    private Button addButton, editButton, deleteButton, rentButton, detailsButton;

    // Создаём репозиторий автомобилей
    private final CarRepository repo = new CarRepository();
    // Создаём сервис автомобилей на основе репозитория
    private final CarService service = new CarService(repo);
    // Создаём репозиторий аренд для оформления новых бронирований
    private final RentalRepository rentals = new RentalRepository();

    // =========================================================================
    // Блок: Инициализация экрана автопарка
    // =========================================================================
    // Настраиваем видимость кнопок по роли, фабрику ячеек списка и загружаем данные
    @FXML
    private void initialize() {
        // Определяем, является ли текущий пользователь администратором
        boolean admin = SessionManager.hasRole("ADMIN");
        // Показываем кнопку добавления только администратору
        addButton.setVisible(admin);
        // Управляем участием кнопки добавления в раскладке
        addButton.setManaged(admin);
        // Показываем кнопку редактирования только администратору
        editButton.setVisible(admin);
        // Управляем участием кнопки редактирования в раскладке
        editButton.setManaged(admin);
        // Показываем кнопку удаления только администратору
        deleteButton.setVisible(admin);
        // Управляем участием кнопки удаления в раскладке
        deleteButton.setManaged(admin);
        // Подключаем кастомную ячейку отображения автомобиля с миниатюрой и бейджем
        carList.setCellFactory(v -> Ui.carCell());
        // Блокируем кнопки действий над выбранным авто, пока в списке ничего не выбрано
        for (Button b : new Button[] { rentButton, detailsButton, editButton, deleteButton }) {
            // Привязываем свойство disable кнопки к отсутствию выделенного элемента
            b.disableProperty().bind(carList.getSelectionModel().selectedItemProperty().isNull());
        }
        // Задаём текст-заглушку для пустого списка автомобилей
        carList.setPlaceholder(Ui.empty("No vehicles match your search."));
        // Загружаем первоначальный список машин и категорий
        reload();
    }

    // =========================================================================
    // Блок: Поиск, фильтрация и перезагрузка списка автомобилей
    // =========================================================================
    // Обработчик кнопки поиска и нажатия Enter в строке поиска
    @FXML
    private void search() {
        // Перезагружаем список с учётом текущего текста поиска
        reload();
    }

    // Обработчик кнопки сброса всех фильтров
    @FXML
    private void resetFilters() {
        // Очищаем поле текстового поиска
        search.clear();
        // Сбрасываем выбранную категорию
        category.getSelectionModel().clearSelection();
        // Очищаем минимальную цену
        minPrice.clear();
        // Очищаем максимальную цену
        maxPrice.clear();
        // Заново загружаем полный список машин
        reload();
    }

    // Обработчик кнопки применения фильтров по категории и цене
    @FXML
    private void filter() {
        // Пытаемся разобрать лимиты цен и выполнить фильтрацию через CarService
        try {
            // Если минимальная цена не введена, используем 0
            double min = minPrice.getText().isBlank() ? 0 : Double.parseDouble(minPrice.getText());
            // Если максимальная цена не введена, используем Double.MAX_VALUE
            double max = maxPrice.getText().isBlank() ? Double.MAX_VALUE : Double.parseDouble(maxPrice.getText());
            // Обновляем список автомобилей отфильтрованными результатами
            carList.setItems(FXCollections.observableArrayList(service.filterCars(category.getValue(), min, max)));
        } catch (UnsupportedOperationException e) {
            // Показываем уведомление, если метод фильтрации не реализован
            new Alert(
                Alert.AlertType.INFORMATION,
                "Advanced filtering is a student task. Complete CarService.filterCars() as described in STUDENT_TASKS.md."
            ).showAndWait();
        } catch (Exception e) {
            // Сообщаем пользователю о некорректных значениях границ цены
            alert("Enter valid price limits", e);
        }
    }

    // Загружаем автомобили из БД, обновляем список категорий и применяем текстовый поиск
    private void reload() {
        // Пытаемся получить данные из репозитория
        try {
            // Для админа берём все машины, для клиента — только доступные
            var all = SessionManager.hasRole("ADMIN") ? repo.all("") : repo.available();
            // Обновляем выпадающий список уникальных отсортированных категорий
            category.setItems(FXCollections.observableArrayList(all.stream().map(Car::category).distinct().sorted().toList()));
            // Фильтруем машины по совпадению строки поиска с маркой, моделью или категорией
            var rows = all.stream()
                .filter(c -> (c.brand() + " " + c.model() + " " + c.category()).toLowerCase().contains((search.getText() == null ? "" : search.getText()).toLowerCase()))
                .toList();
            // Отображаем отфильтрованные автомобили в ListView
            carList.setItems(FXCollections.observableArrayList(rows));
        } catch (Exception e) {
            // Выводим сообщение об ошибке загрузки автомобилей
            alert("Could not load cars", e);
        }
    }

    // =========================================================================
    // Блок: Просмотр подробной информации об автомобиле
    // =========================================================================
    // Открываем модальное окно car-details.fxml для выбранного автомобиля
    @FXML
    private void details() {
        // Получаем выбранный в списке автомобиль
        Car c = carList.getSelectionModel().getSelectedItem();
        // Если ничего не выбрано, выходим
        if (c == null) {
            return;
        }
        // Пытаемся загрузить и открыть окно деталей
        try {
            // Передаём выбранный автомобиль контроллеру деталей
            CarDetailsController.selected = c;
            // Создаём загрузчик для разметки car-details.fxml
            FXMLLoader l = new FXMLLoader(getClass().getResource("/fxml/car-details.fxml"));
            // Создаём новое окно Stage
            Stage s = new Stage();
            // Задаём заголовок окна деталей
            s.setTitle("Vehicle details");
            // Загружаем сцену из FXML и назначаем окну
            s.setScene(new javafx.scene.Scene(l.load()));
            // Подключаем общую таблицу стилей style.css
            s.getScene().getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
            // Устанавливаем родительское окно
            s.initOwner(carList.getScene().getWindow());
            // Делаем окно модальным относительно родительского окна
            s.initModality(Modality.WINDOW_MODAL);
            // Показываем окно и ждём его закрытия
            s.showAndWait();
        } catch (Exception e) {
            // Сообщаем об ошибке открытия окна деталей
            alert("Could not show details", e);
        }
    }

    // =========================================================================
    // Блок: Оформление бронирования (аренды) выбранного автомобиля
    // =========================================================================
    // Открываем диалог выбора дат и создаём новую активную аренду
    @FXML
    private void reserve() {
        // Получаем выбранный автомобиль
        Car c = carList.getSelectionModel().getSelectedItem();
        // Если автомобиль не выбран, выходим
        if (c == null) {
            return;
        }
        // Создаём диалог подтверждения бронирования
        Dialog<ButtonType> d = new Dialog<>();
        // Устанавливаем заголовок с названием модели
        d.setTitle("Rent " + c.model());
        // Создаём поля выбора дат начала (сегодня) и возврата (завтра)
        DatePicker from = new DatePicker(LocalDate.now()), to = new DatePicker(LocalDate.now().plusDays(1));
        // Заполняем диалог подписями, полями дат и суточной ставкой
        d.getDialogPane().setContent(
            new VBox(
                8,
                new Label("Rental start date"),
                from,
                new Label("Return date"),
                to,
                new Label(String.format("Daily rate $%.2f", c.pricePerDay()))
            )
        );
        // Добавляем кнопки оформления аренды и отмены
        d.getDialogPane().getButtonTypes().addAll(new ButtonType("Rent car now", ButtonBar.ButtonData.OK_DONE), ButtonType.CANCEL);
        // Показываем диалог и обрабатываем нажатую кнопку
        d.showAndWait().ifPresent(b -> {
            // Если нажата не кнопка подтверждения аренды, ничего не делаем
            if (b.getButtonData() != ButtonBar.ButtonData.OK_DONE) {
                return;
            }
            // Пытаемся проверить даты и сохранить аренду в базе данных
            try {
                // Проверяем, что даты выбраны, начало не в прошлом и дата возврата позже начала
                if (from.getValue() == null || to.getValue() == null || from.getValue().isBefore(LocalDate.now()) || !to.getValue().isAfter(from.getValue())) {
                    throw new IllegalArgumentException("Choose a start date today or later and a return date after it.");
                }
                // Вычисляем количество дней аренды
                long days = java.time.temporal.ChronoUnit.DAYS.between(from.getValue(), to.getValue());
                // Создаём запись аренды в репозитории
                rentals.create(
                    SessionManager.getUser().id(),
                    c.id(),
                    from.getValue().toString(),
                    to.getValue().toString(),
                    days * c.pricePerDay()
                );
                // Обновляем открытый экран "Мои аренды", если он активен
                MyRentalsController.refreshCurrent();
                // Показываем уведомление об успешном оформлении аренды
                new Alert(
                    Alert.AlertType.INFORMATION,
                    "Car rented successfully. It now appears in My rentals as ACTIVE."
                ).showAndWait();
            } catch (Exception e) {
                // Показываем ошибку бронирования
                alert("Could not rent this car", e);
            }
        });
    }

    // =========================================================================
    // Блок: Добавление, редактирование и удаление автомобиля (администратор)
    // =========================================================================
    // Открываем форму добавления нового автомобиля
    @FXML
    private void add() {
        // Указываем форме режим создания нового автомобиля
        CarFormController.editing = null;
        // Передаём колбэк обновления списка после сохранения
        CarFormController.refresh = () -> reload();
        // Открываем модальное окно формы автомобиля
        openForm();
    }

    // Открываем форму редактирования выбранного автомобиля
    @FXML
    private void edit() {
        // Получаем выбранный автомобиль
        Car c = carList.getSelectionModel().getSelectedItem();
        // Если автомобиль выбран, настраиваем и открываем форму редактирования
        if (c != null) {
            // Передаём редактируемый автомобиль в контроллер формы
            CarFormController.editing = c;
            // Передаём колбэк обновления списка после сохранения
            CarFormController.refresh = () -> reload();
            // Открываем модальное окно формы автомобиля
            openForm();
        }
    }

    // Загружаем и отображаем модальное окно car-form.fxml
    private void openForm() {
        // Пытаемся загрузить FXML формы и показать модальное окно
        try {
            // Создаём новое окно Stage
            Stage s = new Stage();
            // Устанавливаем заголовок окна
            s.setTitle("Vehicle details");
            // Загружаем разметку формы car-form.fxml в сцену
            s.setScene(new javafx.scene.Scene(FXMLLoader.load(getClass().getResource("/fxml/car-form.fxml"))));
            // Подключаем файл стилей style.css
            s.getScene().getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
            // Задаём родительское окно
            s.initOwner(carList.getScene().getWindow());
            // Делаем форму модальной относительно окна-владельца
            s.initModality(Modality.WINDOW_MODAL);
            // Отображаем форму и ожидаем её закрытия
            s.showAndWait();
        } catch (Exception e) {
            // Сообщаем об ошибке открытия формы
            alert("Could not open vehicle form", e);
        }
    }

    // Удаляем выбранный автомобиль из базы данных
    @FXML
    private void delete() {
        // Получаем выбранный автомобиль
        Car c = carList.getSelectionModel().getSelectedItem();
        // Если ничего не выбрано, выходим
        if (c == null) {
            return;
        }
        // Пытаемся удалить автомобиль и обновить список
        try {
            // Удаляем автомобиль через репозиторий
            repo.delete(c.id());
            // Перезагружаем список автомобилей
            reload();
        } catch (Exception e) {
            // Сообщаем, если автомобиль нельзя удалить
            alert("Vehicle cannot be deleted", e);
        }
    }

    // =========================================================================
    // Блок: Показ диалогового сообщения об ошибке
    // =========================================================================
    // Выводим модальный Alert с текстом исключения
    private void alert(String t, Exception e) {
        // Создаём и показываем окно ошибки с текстом исключения или запасным текстом
        new Alert(Alert.AlertType.ERROR, e.getMessage() == null ? "Please try again" : e.getMessage()).showAndWait();
    }
}
