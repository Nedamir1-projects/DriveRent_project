// Указываем пакет контроллеров JavaFX
package com.driverent.controllers;

// Импортируем главный класс приложения для переключения экранов
import com.driverent.Main;
// Импортируем менеджер сессии для доступа к текущему пользователю
import com.driverent.SessionManager;
// Импортируем модель аренды
import com.driverent.models.Rental;
// Импортируем модель пользователя
import com.driverent.models.User;
// Импортируем репозиторий аренд для загрузки статистики
import com.driverent.repositories.RentalRepository;
import com.driverent.services.AnalyticsService;
// Импортируем утилиту создания наблюдаемых списков
import javafx.collections.FXCollections;
// Импортируем аннотацию @FXML
import javafx.fxml.FXML;
// Импортируем базовый класс визуального узла сцены
import javafx.scene.Node;
// Импортируем текстовую метку
import javafx.scene.control.Label;
// Импортируем компонент списка
import javafx.scene.control.ListView;
// Импортируем группу переключателей бокового меню
import javafx.scene.control.ToggleGroup;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
// Импортируем контейнер наложения экранов StackPane
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

// Импортируем Locale для приведения первой буквы аватара к верхнему регистру
import java.util.Locale;

// =========================================================================
// Блок: Контроллер панели управления администратора и клиента (DashboardController)
// =========================================================================
// Управляет профилем в боковом меню, переключением разделов, статистикой и выходом
public class DashboardController {

    // =========================================================================
    // Блок: FXML-элементы интерфейса панели управления
    // =========================================================================
    // Привязываем метки имени, роли, аватара и счётчиков статистики аренд
    @FXML
    private Label username, role, avatar, totalRentals, activeRentals, completedRentals;

    // Привязываем список последних аренд на вкладке обзора
    @FXML
    private ListView<Rental> recentRentals;

    // Привязываем контейнер StackPane со всеми экранами разделов
    @FXML
    private StackPane views;

    @FXML
    private VBox revenueContent;

    // Привязываем группу кнопок боковой навигации
    @FXML
    private ToggleGroup nav;

    // =========================================================================
    // Блок: Инициализация панели управления и загрузка статистики
    // =========================================================================
    // Настраиваем данные профиля, слушатель навигации и загружаем сводку аренд
    @FXML
    private void initialize() {
        // ---------------------------------------------------------------------
        // Подраздел: Проверка сессии и заполнение профиля в сайдбаре
        // ---------------------------------------------------------------------
        // Если пользователь не авторизован, возвращаем его на экран входа
        if (!SessionManager.isLoggedIn()) {
            Main.showFXML("login.fxml");
            return;
        }
        // Получаем данные текущего пользователя из сессии
        User user = SessionManager.getUser();
        // Определяем, является ли пользователь администратором
        boolean admin = SessionManager.hasRole("ADMIN");
        // Отображаем имя пользователя в боковой панели
        username.setText(user.username());
        // Если метка роли присутствует в разметке, выводим читаемое название роли
        if (role != null) {
            role.setText(admin ? "Administrator" : "Customer");
        }
        // Если метка аватара присутствует, ставим первую заглавную букву логина или "?"
        if (avatar != null) {
            avatar.setText(user.username().isEmpty() ? "?" : user.username().substring(0, 1).toUpperCase(Locale.ROOT));
        }

        // ---------------------------------------------------------------------
        // Подраздел: Настройка переключения разделов бокового меню
        // ---------------------------------------------------------------------
        // Кнопки бокового меню переключают видимый экран; одна кнопка всегда остаётся активной
        nav.selectedToggleProperty().addListener((o, previous, current) -> {
            // Если пользователь кликнул по уже активной кнопке и снял выделение, возвращаем его обратно
            if (current == null) {
                if (previous != null) {
                    previous.setSelected(true);
                }
                return;
            }
            // Показываем экран с индексом, записанным в userData выбранной кнопки
            show(Integer.parseInt(String.valueOf(current.getUserData())));
        });
        // Отображаем стартовый экран обзора с индексом 0
        show(0);

        // ---------------------------------------------------------------------
        // Подраздел: Настройка списка последних аренд и подсчёт статистики
        // ---------------------------------------------------------------------
        // Если список последних аренд присутствует в разметке, настраиваем его ячейки и заглушку
        if (recentRentals != null) {
            // Назначаем фабрику ячеек аренды (с именем пользователя для админа)
            recentRentals.setCellFactory(v -> Ui.rentalCell(admin));
            // Устанавливаем заглушку на случай отсутствия аренд
            recentRentals.setPlaceholder(Ui.empty("No rentals yet."));
        }
        // Пытаемся загрузить аренды из БД и заполнить карточки статистики
        try {
            // Для админа берём все аренды, для клиента — только его собственные
            var rows = admin ? new RentalRepository().all() : new RentalRepository().forUser(user.id());
            // Записываем общее количество аренд
            totalRentals.setText(String.valueOf(rows.size()));
            // Подсчитываем и записываем количество активных аренд
            activeRentals.setText(String.valueOf(rows.stream().filter(r -> r.status().equals("ACTIVE")).count()));
            // Подсчитываем и записываем количество завершённых аренд
            completedRentals.setText(String.valueOf(rows.stream().filter(r -> r.status().equals("COMPLETED")).count()));
            // Показываем до 5 последних аренд в списке recentRentals
            if (recentRentals != null) {
                recentRentals.setItems(FXCollections.observableArrayList(rows.stream().limit(5).toList()));
            }
        } catch (Exception e) {
            // При ошибке загрузки данных выводим заглушку о недоступности сведений
            if (recentRentals != null) {
                recentRentals.setPlaceholder(Ui.empty("Rental information is unavailable."));
            }
        }
    }

    // =========================================================================
    // Блок: Переключение активного экрана внутри StackPane
    // =========================================================================
    // Делаем видимым только дочерний экран с указанным индексом, скрывая остальные
    private void show(int index) {
        // Проходим по всем дочерним узлам контейнера views
        for (int i = 0; i < views.getChildren().size(); i++) {
            // Получаем i-й дочерний узел
            Node n = views.getChildren().get(i);
            // Определяем, должен ли этот экран быть активным
            boolean on = i == index;
            // Устанавливаем видимость узла
            n.setVisible(on);
            // Управляем участием узла в компоновке (скрытые экраны не занимают место)
            n.setManaged(on);
        }
        if (index == 4 && revenueContent != null) {
            loadRevenue();
        }
    }

    private void loadRevenue() {
        revenueContent.getChildren().clear();
        try {
            var totals = new AnalyticsService().calculateRevenueByMonth();
            if (totals.isEmpty()) {
                revenueContent.getChildren().add(new Label(
                    "No completed rentals yet. Mark rentals completed on the Rentals tab to see monthly revenue."
                ));
                return;
            }
            CategoryAxis x = new CategoryAxis();
            x.setLabel("Month");
            NumberAxis y = new NumberAxis();
            y.setLabel("Revenue ($)");
            BarChart<String, Number> chart = new BarChart<>(x, y);
            chart.setTitle("Completed rental revenue");
            chart.setLegendVisible(false);
            chart.setPrefHeight(420);
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            totals.forEach((month, revenue) -> series.getData().add(
                new XYChart.Data<>(month.toString(), revenue)
            ));
            chart.getData().add(series);
            revenueContent.getChildren().add(chart);
        } catch (Exception e) {
            revenueContent.getChildren().add(new Label(
                "Revenue data could not be loaded: " + e.getMessage()
            ));
        }
    }

    // =========================================================================
    // Блок: Выход из учётной записи
    // =========================================================================
    // Обработчик кнопки Log out: сбрасываем сессию и возвращаемся на экран входа
    @FXML
    private void logout() {
        // Очищаем данные текущего пользователя в SessionManager
        SessionManager.logout();
        // Переключаем главное окно обратно на экран login.fxml
        Main.showFXML("login.fxml");
    }
}
