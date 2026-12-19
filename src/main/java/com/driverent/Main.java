// Указываем корневой пакет приложения
package com.driverent;

// Импортируем класс инициализации базы данных
import com.driverent.config.DatabaseConfig;
// Импортируем все модели данных (Car, Rental, User и перечисления)
import com.driverent.models.*;
// Импортируем репозитории для работы с таблицами базы данных
import com.driverent.repositories.*;
// Импортируем сервисы бизнес-логики и аналитики
import com.driverent.services.*;
// Импортируем утилиту валидации электронной почты
import com.driverent.utils.ValidationUtil;
// Импортируем базовый класс JavaFX-приложения
import javafx.application.Application;
// Импортируем вспомогательный класс для создания наблюдаемых списков
import javafx.collections.FXCollections;
// Импортируем классы геометрии и выравнивания (Insets, Pos)
import javafx.geometry.*;
// Импортируем базовые классы сцены и узлов интерфейса
import javafx.scene.*;
// Импортируем элементы управления JavaFX (кнопки, поля, списки, диалоги)
import javafx.scene.control.*;
// Импортируем компоненты для построения графиков и диаграмм
import javafx.scene.chart.*;
// Импортируем контейнеры компоновки (VBox, HBox, BorderPane, GridPane и др.)
import javafx.scene.layout.*;
// Импортируем класс работы с цветами
import javafx.scene.paint.Color;
// Импортируем загрузчик FXML-разметки
import javafx.fxml.FXMLLoader;
// Импортируем классы окон (Stage, Window)
import javafx.stage.*;
// Импортируем класс исключений SQL
import java.sql.SQLException;
// Импортируем классы даты и времени (LocalDate и др.)
import java.time.*;

// =========================================================================
// Блок: Главный класс JavaFX-приложения (Main)
// =========================================================================
// Наследуемся от javafx.application.Application для запуска графического интерфейса
public class Main extends Application {

    // =========================================================================
    // Блок: Поля приложения и активный экземпляр
    // =========================================================================
    // Создаём репозиторий пользователей для операций аутентификации и регистрации
    private final UserRepository users = new UserRepository();
    // Создаём репозиторий автомобилей для управления автопарком
    private final CarRepository cars = new CarRepository();
    // Создаём репозиторий аренд для управления бронированиями
    private final RentalRepository rentals = new RentalRepository();
    // Создаём сервис автомобилей на основе репозитория cars
    private final CarService carService = new CarService(cars);
    // Храним ссылку на главное окно приложения
    private Stage stage;
    // Задаём константу фирменного зелёного цвета
    private static final String GREEN = "#163D2B";
    // Храним статическую ссылку на текущий активный экземпляр приложения
    private static Main ACTIVE;

    // Возвращаем активный экземпляр приложения Main
    public static Main app() {
        // Отдаём сохранённую ссылку ACTIVE
        return ACTIVE;
    }

    // Конструктор главного класса приложения
    public Main() {
        // Сохраняем текущий экземпляр приложения в статическое поле ACTIVE
        ACTIVE = this;
    }

    // =========================================================================
    // Блок: Запуск приложения и глобальное подключение стилей
    // =========================================================================
    // Переопределяем точку входа JavaFX для инициализации окна и БД
    @Override
    public void start(Stage primary) {
        // Сохраняем главное окно Stage, переданное платформой JavaFX
        stage = primary;
        // Подключаем глобальный слушатель для применения CSS ко всем новым окнам
        installStyles();
        // Пытаемся инициализировать таблицы и стартовые данные SQLite
        try {
            // Запускаем создание таблиц и начальное заполнение базы
            DatabaseConfig.initialize();
        } catch (Exception e) {
            // Показываем диалог ошибки, если база данных не смогла инициализироваться
            error("Database could not be initialized", e);
            // Прекращаем запуск интерфейса при критической ошибке БД
            return;
        }
        // Устанавливаем заголовок главного окна приложения
        stage.setTitle("DriveRent · Car Rental Management");
        // Открываем стартовый экран входа из FXML
        showFXML("login.fxml");
    }

    // Подключаем таблицу стилей /style.css ко всем окнам и диалогам, открываемым позже
    private static void installStyles() {
        // Получаем внешний URL файла стилей style.css из ресурсов
        String css = Main.class.getResource("/style.css").toExternalForm();
        // Создаём слушатель списка открытых окон JavaFX
        javafx.collections.ListChangeListener<Window> listener = c -> {
            // Обрабатываем каждое изменение в списке окон
            while (c.next()) {
                // Пропускаем события, не связанные с добавлением нового окна
                if (!c.wasAdded()) {
                    continue;
                }
                // Проходим по всем только что добавленным окнам
                for (Window w : c.getAddedSubList()) {
                    // Обрабатываем только окна типа Stage
                    if (!(w instanceof Stage)) {
                        continue;
                    }
                    // Создаём действие для добавления CSS к сцене окна, если его ещё нет
                    Runnable apply = () -> {
                        // Получаем текущую сцену окна
                        Scene sc = w.getScene();
                        // Если сцена существует и ещё не содержит наш CSS, добавляем его
                        if (sc != null && !sc.getStylesheets().contains(css)) {
                            sc.getStylesheets().add(css);
                        }
                    };
                    // Сразу применяем стили к уже установленной сцене
                    apply.run();
                    // Подписываемся на смену сцены окна, чтобы стили применялись и к новым сценам
                    w.sceneProperty().addListener((o, a, b) -> apply.run());
                }
            }
        };
        // Регистрируем слушатель в глобальном списке окон JavaFX
        Window.getWindows().addListener(listener);
    }

    // =========================================================================
    // Блок: Навигация по FXML-экранам и базовая настройка сцены
    // =========================================================================
    // Загружаем и отображаем указанный FXML-экран в главном окне
    public static void showFXML(String name) {
        // Пытаемся загрузить FXML и переключить сцену
        try {
            // Получаем ссылку на активный экземпляр приложения
            Main app = ACTIVE;
            // Создаём загрузчик FXML по пути внутри папки ресурсов /fxml/
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("/fxml/" + name));
            // Загружаем дерево узлов интерфейса из FXML-файла
            Parent view = loader.load();
            // Создаём новую сцену размером 1180x780 пикселей
            Scene scene = new Scene(view, 1180, 780);
            // Подключаем таблицу стилей style.css к созданной сцене
            scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
            // Устанавливаем новую сцену в главное окно
            app.stage.setScene(scene);
            // Задаём минимальную ширину окна 900 пикселей
            app.stage.setMinWidth(900);
            // Задаём минимальную высоту окна 620 пикселей
            app.stage.setMinHeight(620);
            // Отображаем главное окно на экране
            app.stage.show();
        } catch (Exception e) {
            // Выводим стек вызовов исключения в консоль для диагностики
            e.printStackTrace();
            // Показываем пользователю сообщение об ошибке открытия экрана
            new Alert(Alert.AlertType.ERROR, "Could not open screen: " + name).showAndWait();
        }
    }

    // Переходим на панель управления в зависимости от роли вошедшего пользователя
    public static void goDashboard() {
        // Если роль ADMIN — открываем панель администратора, иначе панель клиента
        showFXML(SessionManager.hasRole("ADMIN") ? "admin-dashboard.fxml" : "user-dashboard.fxml");
    }

    // Применяем общие стили и размеры главного окна для программно созданных сцен
    private void base(Scene s) {
        // Подключаем файл стилей style.css к переданной сцене
        s.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
        // Устанавливаем сцену в главное окно
        stage.setScene(s);
        // Ограничиваем минимальную ширину окна
        stage.setMinWidth(900);
        // Ограничиваем минимальную высоту окна
        stage.setMinHeight(620);
        // Устанавливаем начальную ширину окна
        stage.setWidth(1180);
        // Устанавливаем начальную высоту окна
        stage.setHeight(780);
        // Показываем окно пользователю
        stage.show();
    }

    // =========================================================================
    // Блок: Вспомогательные фабрики элементов интерфейса
    // =========================================================================
    // Создаём стандартный контейнер страницы с надзаголовком, заголовком и подзаголовком
    private VBox page(String eyebrow, String title, String subtitle) {
        // Создаём вертикальный контейнер с интервалом 8 пикселей между элементами
        VBox v = new VBox(8);
        // Устанавливаем внутренние отступы страницы
        v.setPadding(new Insets(32, 38, 24, 38));
        // Создаём надзаголовок в верхнем регистре
        Label e = new Label(eyebrow.toUpperCase());
        // Назначаем CSS-класс eyebrow
        e.getStyleClass().add("eyebrow");
        // Создаём основной заголовок страницы
        Label t = new Label(title);
        // Назначаем CSS-класс title
        t.getStyleClass().add("title");
        // Создаём поясняющий подзаголовок страницы
        Label sub = new Label(subtitle);
        // Назначаем CSS-класс subtitle
        sub.getStyleClass().add("subtitle");
        // Добавляем все три текстовые метки в контейнер
        v.getChildren().addAll(e, t, sub);
        // Возвращаем готовый контейнер страницы
        return v;
    }

    // Создаём стилизованную основную или второстепенную кнопку
    private Button button(String s, boolean primary) {
        // Создаём кнопку с указанным текстом
        Button b = new Button(s);
        // Добавляем CSS-класс primary или secondary в зависимости от флага
        b.getStyleClass().add(primary ? "primary" : "secondary");
        // Возвращаем готовую кнопку
        return b;
    }

    // Создаём не закрываемую вкладку для TabPane
    private Tab tab(String title, Node n) {
        // Создаём вкладку с заголовком и содержимым
        Tab t = new Tab(title, n);
        // Отключаем возможность закрытия вкладки пользователем
        t.setClosable(false);
        // Возвращаем созданную вкладку
        return t;
    }

    // Создаём карточку статистического показателя с подписью и значением
    private VBox stat(String label, String value) {
        // Создаём вертикальный контейнер с интервалом 8 пикселей
        VBox b = new VBox(8);
        // Назначаем CSS-класс карточки статистики stat
        b.getStyleClass().add("stat");
        // Создаём метку названия показателя
        Label l = new Label(label);
        // Назначаем CSS-класс eyebrow
        l.getStyleClass().add("eyebrow");
        // Создаём метку числового значения
        Label v = new Label(value);
        // Назначаем CSS-класс stat-value
        v.getStyleClass().add("stat-value");
        // Добавляем подпись и значение в карточку
        b.getChildren().addAll(l, v);
        // Задаём минимальную ширину карточки 170 пикселей
        b.setMinWidth(170);
        // Возвращаем готовую карточку
        return b;
    }

    // =========================================================================
    // Блок: Программный экран входа (авторизация)
    // =========================================================================
    // Отображаем экран входа, построенный программно на JavaFX
    private void showLogin() {
        // Создаём корневой вертикальный контейнер с интервалом 22 пикселя
        VBox root = new VBox(22);
        // Центрируем содержимое по горизонтали и вертикали
        root.setAlignment(Pos.CENTER);
        // Назначаем фоновый CSS-класс auth-bg
        root.getStyleClass().add("auth-bg");
        // Создаём карточку формы входа с интервалом 16 пикселей
        VBox card = new VBox(16);
        // Ограничиваем максимальную ширину карточки 400 пикселями
        card.setMaxWidth(400);
        // Назначаем CSS-класс auth-card
        card.getStyleClass().add("auth-card");
        // Создаём логотип-название бренда
        Label brand = new Label("DRIVERENT");
        // Назначаем CSS-класс brand
        brand.getStyleClass().add("brand");
        // Создаём приветственный заголовок
        Label title = new Label("Welcome back");
        // Назначаем CSS-класс title
        title.getStyleClass().add("title");
        // Создаём поясняющий подзаголовок
        Label sub = new Label("Sign in to manage your next journey.");
        // Назначаем CSS-класс subtitle
        sub.getStyleClass().add("subtitle");
        // Создаём поле для ввода логина или email
        TextField identity = new TextField();
        // Задаём текст-подсказку для поля логина
        identity.setPromptText("Username or email");
        // Создаём поле для ввода пароля
        PasswordField password = new PasswordField();
        // Задаём текст-подсказку для поля пароля
        password.setPromptText("Password");
        // Создаём основную кнопку входа
        Button login = button("Sign in", true);
        // Создаём ссылку перехода к экрану регистрации
        Hyperlink signup = new Hyperlink("Create an account");
        // Создаём метку для вывода сообщений об ошибке входа
        Label msg = new Label();
        // Помещаем все элементы формы в карточку
        card.getChildren().addAll(brand, title, sub, identity, password, login, msg, signup);
        // Растягиваем кнопку входа на всю ширину карточки
        login.setMaxWidth(Double.MAX_VALUE);
        // Назначаем обработчик нажатия на кнопку входа
        login.setOnAction(e -> {
            // Пытаемся выполнить аутентификацию пользователя
            try {
                // Считываем введённый пароль
                String entered = password.getText();
                // Проверяем учётные данные через репозиторий пользователей
                User u = users.authenticate(identity.getText().trim(), entered.toCharArray());
                // Если пользователь не найден или пароль неверен
                if (u == null) {
                    // Выводим сообщение о неверных данных входа
                    msg.setText("Those sign-in details did not match.");
                    // Подсвечиваем сообщение стилем ошибки
                    msg.getStyleClass().add("error");
                } else {
                    // Сохраняем пользователя в активной сессии
                    SessionManager.login(u);
                    // Если администратор вошёл с временным паролем по умолчанию, предлагаем сменить его
                    if (u.role().equals("ADMIN") && entered.equals("ChangeMe123!")) {
                        // Создаём диалог ввода нового пароля
                        TextInputDialog d = new TextInputDialog();
                        // Устанавливаем заголовок окна диалога
                        d.setTitle("Update temporary password");
                        // Устанавливаем текст шапки диалога
                        d.setHeaderText("Set a new administrator password");
                        // Устанавливаем пояснение к полю ввода
                        d.setContentText("New password (8+ characters):");
                        // Показываем диалог и обрабатываем введённый пароль
                        d.showAndWait().ifPresent(pw -> {
                            // Проверяем минимальную длину нового пароля (не менее 8 символов)
                            if (pw.length() >= 8) {
                                // Пытаемся обновить пароль в базе данных
                                try {
                                    // Сохраняем новый хеш пароля для администратора
                                    users.changePassword(u.id(), pw.toCharArray());
                                } catch (Exception ex) {
                                    // Показываем ошибку, если пароль не удалось обновить
                                    error("Could not update password", ex);
                                }
                            }
                        });
                    }
                    // Открываем главную панель управления
                    showDashboard();
                }
            } catch (Exception ex) {
                // Показываем диалог ошибки при сбое авторизации
                error("Sign in failed", ex);
            }
        });
        // Назначаем переход к экрану регистрации при нажатии на ссылку
        signup.setOnAction(e -> showRegister());
        // Добавляем карточку на корневой контейнер
        root.getChildren().add(card);
        // Отображаем сцену входа в главном окне
        base(new Scene(root));
    }

    // =========================================================================
    // Блок: Программный экран регистрации пользователя
    // =========================================================================
    // Отображаем экран создания новой учётной записи
    private void showRegister() {
        // Создаём страницу регистрации с заголовком и подзаголовком
        VBox box = page("Account", "Create your account", "A few details, then you are ready to go.");
        // Назначаем CSS-класс страницы page
        box.getStyleClass().add("page");
        // Создаём текстовые поля для имени пользователя и email
        TextField name = new TextField(), email = new TextField();
        // Создаём поля для пароля и его подтверждения
        PasswordField pw = new PasswordField(), confirm = new PasswordField();
        // Задаём подсказку для поля имени пользователя
        name.setPromptText("Username");
        // Задаём подсказку для поля email
        email.setPromptText("Email");
        // Задаём подсказку для поля пароля
        pw.setPromptText("Password (at least 8 characters)");
        // Задаём подсказку для поля подтверждения пароля
        confirm.setPromptText("Confirm password");
        // Создаём метку для отображения ошибок валидации
        Label msg = new Label();
        // Создаём кнопку отправки формы регистрации
        Button submit = button("Create account", true);
        // Создаём кнопку возврата к экрану входа
        Button back = button("Back to sign in", false);
        // Назначаем обработчик нажатия на кнопку регистрации
        submit.setOnAction(e -> {
            // Считываем и обрезаем пробелы у имени и email
            String n = name.getText().trim(), em = email.getText().trim();
            // Проверяем, что все поля формы заполнены
            if (n.isBlank() || em.isBlank() || pw.getText().isBlank() || confirm.getText().isBlank()) {
                // Просим пользователя заполнить все поля
                msg.setText("Please complete every field.");
            } else if (!ValidationUtil.validEmail(em)) {
                // Сообщаем о некорректном формате email
                msg.setText("Enter a valid email address.");
            } else if (pw.getText().length() < 8) {
                // Сообщаем о слишком коротком пароле
                msg.setText("Password must contain at least 8 characters.");
            } else if (!pw.getText().equals(confirm.getText())) {
                // Сообщаем о несовпадении пароля и подтверждения
                msg.setText("Passwords do not match.");
            } else {
                // Пытаемся зарегистрировать пользователя в базе данных
                try {
                    // Сохраняем новую учётную запись с ролью USER
                    users.register(n, em, pw.getText().toCharArray());
                    // Уведомляем об успешном создании аккаунта
                    info("Account created. You can sign in now.");
                    // Возвращаем пользователя на экран входа
                    showLogin();
                } catch (Exception ex) {
                    // Если нарушена уникальность логина или email — выводим понятное сообщение
                    msg.setText(ex.getMessage() != null && ex.getMessage().contains("UNIQUE")
                        ? "That username or email is already registered."
                        : "Could not create account.");
                }
            }
        });
        // Назначаем возврат на экран входа при нажатии на кнопку "Back to sign in"
        back.setOnAction(e -> showLogin());
        // Собираем элементы формы в вертикальный контейнер с интервалом 14 пикселей
        VBox form = new VBox(14, name, email, pw, confirm, submit, msg, back);
        // Ограничиваем максимальную ширину формы 460 пикселями
        form.setMaxWidth(460);
        // Добавляем форму на страницу
        box.getChildren().add(form);
        // Помещаем страницу в центр корневого BorderPane
        BorderPane root = new BorderPane(box);
        // Назначаем корневому контейнеру CSS-класс page
        root.getStyleClass().add("page");
        // Отображаем сцену регистрации
        base(new Scene(root));
    }

    // =========================================================================
    // Блок: Программная главная панель управления (Dashboard)
    // =========================================================================
    // Отображаем главную панель с навигацией и вкладками по роли пользователя
    private void showDashboard() {
        // Если пользователь не авторизован, возвращаем его на экран входа
        if (!SessionManager.isLoggedIn()) {
            showLogin();
            return;
        }
        // Получаем текущего пользователя из сессии
        User u = SessionManager.getUser();
        // Создаём корневой контейнер BorderPane
        BorderPane root = new BorderPane();
        // Назначаем стиль page
        root.getStyleClass().add("page");
        // Создаём верхнюю панель навигации с отступом между элементами 14 пикселей
        HBox nav = new HBox(14);
        // Выравниваем элементы панели по вертикальному центру слева
        nav.setAlignment(Pos.CENTER_LEFT);
        // Задаём внутренние отступы панели навигации
        nav.setPadding(new Insets(16, 32, 16, 32));
        // Назначаем CSS-класс nav
        nav.getStyleClass().add("nav");
        // Создаём логотип бренда в шапке
        Label logo = new Label("DRIVERENT");
        // Назначаем CSS-класс brand
        logo.getStyleClass().add("brand");
        // Показываем имя текущего пользователя
        Label who = new Label("Signed in as " + u.username());
        // Создаём гибкий разделитель для прижатия имени и кнопки выхода вправо
        Region spacer = new Region();
        // Разрешаем разделителю занимать всё доступное пространство по ширине
        HBox.setHgrow(spacer, Priority.ALWAYS);
        // Создаём кнопку выхода из учётной записи
        Button logout = button("Log out", false);
        // При нажатии завершаем сессию и возвращаемся на экран входа
        logout.setOnAction(e -> {
            // Очищаем текущую сессию
            SessionManager.logout();
            // Показываем экран авторизации
            showLogin();
        });
        // Добавляем логотип, разделитель, имя пользователя и кнопку выхода в шапку
        nav.getChildren().addAll(logo, spacer, who, logout);
        // Устанавливаем панель навигации в верхнюю часть BorderPane
        root.setTop(nav);
        // Создаём контейнер вкладок
        TabPane tabs = new TabPane();
        // Запрещаем закрытие любых вкладок
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        // Добавляем вкладку обзора
        tabs.getTabs().add(tab("Overview", overview(u)));
        // Добавляем вкладку автопарка (для админа — Fleet, для клиента — Browse cars)
        tabs.getTabs().add(tab(u.role().equals("ADMIN") ? "Fleet" : "Browse cars", carPage(u.role().equals("ADMIN"))));
        // Добавляем вкладку аренд (для админа — Rentals, для клиента — My rentals)
        tabs.getTabs().add(tab(u.role().equals("ADMIN") ? "Rentals" : "My rentals", rentalPage(u)));
        // Если вошёл администратор, добавляем вкладки пользователей и аналитики выручки
        if (u.role().equals("ADMIN")) {
            // Добавляем вкладку управления пользователями
            tabs.getTabs().add(tab("Users", userPage()));
            // Добавляем вкладку графика доходов по месяцам и обновляем данные при каждом открытии
            Tab revenueTab = tab("Revenue", analyticsPage());
            tabs.getTabs().add(revenueTab);
            tabs.getSelectionModel().selectedItemProperty().addListener((observable, previous, selected) -> {
                if (selected == revenueTab) {
                    revenueTab.setContent(analyticsPage());
                }
            });
        }
        // Помещаем панель вкладок в центр экрана
        root.setCenter(tabs);
        // Отображаем собранную сцену панели управления
        base(new Scene(root));
    }

    // =========================================================================
    // Блок: Вкладка обзора и статистики аренд
    // =========================================================================
    // Формируем содержимое вкладки Overview со статистикой и последними арендами
    private Node overview(User u) {
        // Создаём шапку страницы в зависимости от роли пользователя
        VBox p = page(
            u.role().equals("ADMIN") ? "Operations" : "Your account",
            "Good to see you, " + u.username(),
            u.role().equals("ADMIN") ? "Your rental desk, at a glance." : "Find a car for the road ahead."
        );
        // Пытаемся загрузить аренды и рассчитать счётчики
        try {
            // Загружаем все аренды для администратора или только личные аренды пользователя
            var rs = u.role().equals("ADMIN") ? rentals.all() : rentals.forUser(u.id());
            // Подсчитываем количество активных и завершённых аренд
            long active = rs.stream().filter(r -> r.status().equals("ACTIVE")).count(),
                 done = rs.stream().filter(r -> r.status().equals("COMPLETED")).count();
            // Собираем три карточки статистики в горизонтальный ряд
            HBox stats = new HBox(
                14,
                stat("RENTALS", String.valueOf(rs.size())),
                stat("ACTIVE", String.valueOf(active)),
                stat("COMPLETED", String.valueOf(done))
            );
            // Добавляем блок статистики на страницу
            p.getChildren().add(stats);
            // Создаём заголовок секции последних аренд
            Label recent = new Label("Recent rentals");
            // Назначаем CSS-класс section-title
            recent.getStyleClass().add("section-title");
            // Создаём список из не более чем 5 последних аренд
            ListView<Rental> list = new ListView<>(FXCollections.observableArrayList(rs.stream().limit(5).toList()));
            // Задаём предпочтительную высоту списка
            list.setPrefHeight(270);
            // Добавляем заголовок и список на страницу
            p.getChildren().addAll(recent, list);
        } catch (Exception ex) {
            // Если данные не удалось загрузить, показываем заглушку
            p.getChildren().add(new Label("Rental details are temporarily unavailable."));
        }
        // Возвращаем готовый узел вкладки обзора
        return p;
    }

    // =========================================================================
    // Блок: Вкладка каталога и управления автомобилями
    // =========================================================================
    // Формируем экран просмотра/фильтрации машин и действий администратора или клиента
    private Node carPage(boolean admin) {
        // Создаём страницу с заголовком под роль администратора или клиента
        VBox p = page(
            admin ? "Fleet management" : "The fleet",
            "Cars for every kind of trip",
            admin ? "Maintain your vehicles and daily rates." : "Choose a car, then set your travel dates."
        );
        // Создаём поле текстового поиска по марке, модели или категории
        TextField search = new TextField();
        // Задаём текст-подсказку для поля поиска
        search.setPromptText("Search make, model or category");
        // Создаём выпадающий список выбора категории автомобиля
        ComboBox<String> category = new ComboBox<>();
        // Задаём подсказку для выпадающего списка категорий
        category.setPromptText("Any category");
        // Задаём ширину выпадающего списка
        category.setPrefWidth(160);
        // Создаём поля минимальной и максимальной цены за день
        TextField minPrice = new TextField(), maxPrice = new TextField();
        // Задаём подсказку для минимальной цены
        minPrice.setPromptText("Min per day");
        // Задаём подсказку для максимальной цены
        maxPrice.setPromptText("Max per day");
        // Задаём ширину поля минимальной цены
        minPrice.setPrefWidth(110);
        // Задаём ширину поля максимальной цены
        maxPrice.setPrefWidth(110);
        // Создаём список отображения автомобилей
        ListView<Car> list = new ListView<>();
        // Задаём предпочтительную высоту списка
        list.setPrefHeight(370);
        // Определяем действие фильтрации и обновления списка машин
        Runnable filter = () -> {
            // Пытаемся разобрать лимиты цен и отфильтровать автомобили
            try {
                // Получаем минимальную цену (0, если поле пустое)
                double min = minPrice.getText().isBlank() ? 0 : Double.parseDouble(minPrice.getText());
                // Получаем максимальную цену (Double.MAX_VALUE, если поле пустое)
                double max = maxPrice.getText().isBlank() ? Double.MAX_VALUE : Double.parseDouble(maxPrice.getText());
                // Приводим поисковый запрос к нижнему регистру без крайних пробелов
                String q = search.getText().trim().toLowerCase();
                // Фильтруем машины через сервис по категории/цене и дополнительно по поисковой строке
                var results = carService.filterCars(category.getValue(), min, max).stream()
                    .filter(c -> (c.brand() + " " + c.model() + " " + c.category()).toLowerCase().contains(q))
                    .toList();
                // Отображаем отфильтрованные автомобили в списке
                list.setItems(FXCollections.observableArrayList(results));
            } catch (Exception ex) {
                // Выводим ошибку при некорректных значениях цены
                error("Enter valid price limits", ex);
            }
        };
        // Загружаем список доступных категорий для выпадающего фильтра
        try {
            // Берём все машины для администратора или только доступные для клиента
            var all = admin ? cars.all("") : carService.available();
            // Заполняем ComboBox уникальными отсортированными категориями
            category.setItems(FXCollections.observableArrayList(all.stream().map(Car::category).distinct().sorted().toList()));
        } catch (Exception ex) {
            // Сообщаем об ошибке загрузки фильтров
            error("Could not load car filters", ex);
        }
        // Создаём кнопки поиска, применения фильтров и сброса фильтров
        Button find = button("Search", false), apply = button("Apply filters", false), reset = button("Reset filters", false);
        // Запускаем фильтрацию по нажатию кнопки Search
        find.setOnAction(e -> filter.run());
        // Запускаем фильтрацию по нажатию кнопки Apply filters
        apply.setOnAction(e -> filter.run());
        // Запускаем фильтрацию по нажатию Enter в поле поиска
        search.setOnAction(e -> filter.run());
        // Назначаем обработчик сброса всех фильтров
        reset.setOnAction(e -> {
            // Очищаем поле поиска
            search.clear();
            // Снимаем выбранную категорию
            category.getSelectionModel().clearSelection();
            // Очищаем поле минимальной цены
            minPrice.clear();
            // Очищаем поле максимальной цены
            maxPrice.clear();
            // Повторно загружаем полный список
            filter.run();
        });
        // Собираем панель строки поиска
        HBox tools = new HBox(10, search, find);
        // Собираем панель фильтров категории и цены
        HBox filters = new HBox(10, category, minPrice, maxPrice, apply, reset);
        // Выполняем первоначальную загрузку списка машин
        filter.run();
        // Сохраняем ссылку на действие перезагрузки списка
        Runnable reload = filter::run;
        // Создаём панель кнопок действий над выбранным автомобилем
        HBox actions = new HBox(10);
        // В зависимости от роли показываем кнопки администратора или кнопку бронирования клиента
        if (admin) {
            // Создаём кнопки добавления, редактирования, удаления и смены доступности
            Button add = button("Add vehicle", true),
                   edit = button("Edit selected", false),
                   remove = button("Delete", false),
                   status = button("Toggle availability", false);
            // Добавляем все кнопки администратора на панель действий
            actions.getChildren().addAll(add, edit, remove, status);
            // Открываем пустой диалог добавления автомобиля
            add.setOnAction(e -> carDialog(null, reload));
            // Открываем диалог редактирования для выбранного автомобиля
            edit.setOnAction(e -> {
                // Проверяем, что автомобиль выбран в списке
                if (list.getSelectionModel().getSelectedItem() != null) {
                    carDialog(list.getSelectionModel().getSelectedItem(), reload);
                }
            });
            // Удаляем выбранный автомобиль по нажатию кнопки Delete
            remove.setOnAction(e -> {
                // Получаем выбранный автомобиль
                Car c = list.getSelectionModel().getSelectedItem();
                // Если автомобиль выбран, пытаемся удалить его из базы
                if (c != null) {
                    try {
                        // Удаляем автомобиль по идентификатору
                        cars.delete(c.id());
                        // Обновляем список на экране
                        reload.run();
                    } catch (Exception ex) {
                        // Показываем сообщение, если автомобиль нельзя удалить
                        error("Vehicle cannot be deleted", ex);
                    }
                }
            });
            // Переключаем статус доступности между AVAILABLE и MAINTENANCE
            status.setOnAction(e -> {
                // Получаем выбранный автомобиль
                Car c = list.getSelectionModel().getSelectedItem();
                // Если автомобиль выбран, меняем его статус
                if (c != null) {
                    try {
                        // Инвертируем статус между AVAILABLE и MAINTENANCE
                        cars.setStatus(c.id(), c.status().equals("AVAILABLE") ? "MAINTENANCE" : "AVAILABLE");
                        // Обновляем список на экране
                        reload.run();
                    } catch (Exception ex) {
                        // Сообщаем об ошибке обновления статуса
                        error("Could not update status", ex);
                    }
                }
            });
        } else {
            // Для обычного пользователя создаём кнопку бронирования автомобиля
            Button rent = button("Reserve selected car", true);
            // Добавляем кнопку бронирования на панель действий
            actions.getChildren().add(rent);
            // По нажатию открываем диалог аренды выбранного автомобиля
            rent.setOnAction(e -> {
                // Получаем выбранный автомобиль
                Car c = list.getSelectionModel().getSelectedItem();
                // Если автомобиль выбран, открываем диалог выбора дат аренды
                if (c != null) {
                    rentalDialog(c);
                }
            });
        }
        // Добавляем поиск, фильтры, список и кнопки действий на страницу
        p.getChildren().addAll(tools, filters, list, actions);
        // Возвращаем собранную страницу каталога
        return p;
    }

    // =========================================================================
    // Блок: Диалог добавления и редактирования автомобиля
    // =========================================================================
    // Открываем модальный диалог для создания новой или правки существующей машины
    private void carDialog(Car old, Runnable reload) {
        // Создаём диалог, возвращающий объект Car
        Dialog<Car> d = new Dialog<>();
        // Задаём заголовок в зависимости от режима (добавление или редактирование)
        d.setTitle(old == null ? "Add vehicle" : "Edit vehicle");
        // Создаём кнопку сохранения с типом OK_DONE
        ButtonType save = new ButtonType("Save vehicle", ButtonBar.ButtonData.OK_DONE);
        // Добавляем кнопки сохранения и отмены в диалог
        d.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        // Создаём поля ввода, предварительно заполняя их данными при редактировании
        TextField brand = new TextField(old == null ? "" : old.brand()),
                  model = new TextField(old == null ? "" : old.model()),
                  category = new TextField(old == null ? "" : old.category()),
                  year = new TextField(old == null ? "" : String.valueOf(old.year())),
                  price = new TextField(old == null ? "" : String.valueOf(old.pricePerDay())),
                  image = new TextField(old == null ? "" : old.imagePath());
        // Создаём многострочное поле описания автомобиля
        TextArea desc = new TextArea(old == null ? "" : old.description());
        // Задаём текст-подсказку для описания
        desc.setPromptText("Description");
        // Создаём сеточный контейнер для пар "подпись — поле ввода"
        GridPane g = new GridPane();
        // Задаём вертикальный интервал между строками сетки
        g.setVgap(9);
        // Задаём горизонтальный интервал между столбцами сетки
        g.setHgap(10);
        // Определяем массив подписей для всех полей формы
        String[] labels = { "Brand", "Model", "Category", "Year", "Daily price", "Image path", "Description" };
        // Определяем соответствующий массив компонентов ввода
        Node[] fields = { brand, model, category, year, price, image, desc };
        // Размещаем подписи и поля построчно в сетке
        for (int i = 0; i < labels.length; i++) {
            // Добавляем подпись в первый столбец i-й строки
            g.add(new Label(labels[i]), 0, i);
            // Добавляем поле ввода во второй столбец i-й строки
            g.add(fields[i], 1, i);
        }
        // Устанавливаем сетку в качестве содержимого диалога
        d.getDialogPane().setContent(g);
        // Настраиваем преобразование результата диалога в объект Car
        d.setResultConverter(bt -> {
            // Если нажата не кнопка сохранения, возвращаем null
            if (bt != save) {
                return null;
            }
            // Пытаемся провалидировать данные и собрать объект Car
            try {
                // Проверяем обязательные текстовые поля
                if (brand.getText().isBlank() || model.getText().isBlank() || category.getText().isBlank()) {
                    throw new IllegalArgumentException("Brand, model and category are required.");
                }
                // Создаём и возвращаем объект Car из введённых значений
                return new Car(
                    old == null ? 0 : old.id(),
                    brand.getText() + " " + model.getText(),
                    brand.getText(),
                    model.getText(),
                    category.getText(),
                    Integer.parseInt(year.getText()),
                    Double.parseDouble(price.getText()),
                    desc.getText(),
                    image.getText(),
                    old == null ? "AVAILABLE" : old.status()
                );
            } catch (Exception ex) {
                // При ошибке ввода показываем предупреждение и не возвращаем объект
                error("Check vehicle details", ex);
                return null;
            }
        });
        // Показываем диалог и, если получен объект Car, сохраняем его в базе данных
        d.showAndWait().ifPresent(c -> {
            // Пытаемся записать изменения в репозиторий автомобилей
            try {
                // Сохраняем новый или обновлённый автомобиль
                cars.save(c);
                // Обновляем список автомобилей на экране
                reload.run();
            } catch (Exception ex) {
                // Выводим сообщение об ошибке сохранения
                error("Could not save vehicle", ex);
            }
        });
    }

    // =========================================================================
    // Блок: Диалог оформления аренды автомобиля
    // =========================================================================
    // Открываем диалог выбора дат и создания новой аренды для указанного автомобиля
    private void rentalDialog(Car c) {
        // Создаём диалоговое окно подтверждения аренды
        Dialog<ButtonType> d = new Dialog<>();
        // Задаём заголовок с названием модели автомобиля
        d.setTitle("Rent " + c.model());
        // Создаём календари выбора даты начала (сегодня) и возврата (завтра)
        DatePicker start = new DatePicker(LocalDate.now()), end = new DatePicker(LocalDate.now().plusDays(1));
        // Компонуем подписи, календари и суточную ставку в вертикальный контейнер
        VBox b = new VBox(
            10,
            new Label("Rental start date"),
            start,
            new Label("Return date"),
            end,
            new Label("Daily rate: $" + c.pricePerDay())
        );
        // Устанавливаем содержимое диалога
        d.getDialogPane().setContent(b);
        // Добавляем кнопки подтверждения аренды и отмены
        d.getDialogPane().getButtonTypes().addAll(new ButtonType("Rent car now", ButtonBar.ButtonData.OK_DONE), ButtonType.CANCEL);
        // Показываем диалог и обрабатываем выбор пользователя
        d.showAndWait().ifPresent(x -> {
            // Выполняем оформление только при нажатии кнопки подтверждения
            if (x.getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                // Пытаемся проверить даты и создать запись аренды
                try {
                    // Проверяем корректность выбранного диапазона дат
                    if (start.getValue() == null || end.getValue() == null || start.getValue().isBefore(LocalDate.now()) || !end.getValue().isAfter(start.getValue())) {
                        throw new IllegalArgumentException("Choose a start date today or later and an end date after it.");
                    }
                    // Вычисляем длительность аренды в днях
                    long days = java.time.temporal.ChronoUnit.DAYS.between(start.getValue(), end.getValue());
                    // Создаём аренду в базе данных для текущего пользователя
                    rentals.create(
                        SessionManager.getUser().id(),
                        c.id(),
                        start.getValue().toString(),
                        end.getValue().toString(),
                        days * c.pricePerDay()
                    );
                    // Уведомляем пользователя об успешном оформлении аренды
                    info("Car rented successfully. It is now listed as an active rental.");
                } catch (Exception ex) {
                    // Показываем сообщение об ошибке аренды
                    error("Could not rent this car", ex);
                }
            }
        });
    }

    // =========================================================================
    // Блок: Вкладка управления арендами и смены их статуса
    // =========================================================================
    // Формируем экран списка аренд и кнопок управления статусами
    private Node rentalPage(User u) {
        // Создаём страницу с заголовком под роль администратора или клиента
        VBox p = page(
            u.role().equals("ADMIN") ? "Rental desk" : "Your journeys",
            u.role().equals("ADMIN") ? "Manage reservations" : "My rentals",
            "All changes are saved to the local database."
        );
        // Создаём список аренд
        ListView<Rental> list = new ListView<>();
        // Задаём предпочтительную высоту списка
        list.setPrefHeight(390);
        // Определяем действие перезагрузки аренд из базы данных
        Runnable reload = () -> {
            // Пытаемся получить актуальный список аренд
            try {
                // Загружаем все аренды для администратора или только аренды текущего пользователя
                list.setItems(FXCollections.observableArrayList(u.role().equals("ADMIN") ? rentals.all() : rentals.forUser(u.id())));
            } catch (Exception ex) {
                // Показываем ошибку, если список не удалось загрузить
                error("Could not load rentals", ex);
            }
        };
        // Выполняем первоначальную загрузку аренд
        reload.run();
        // Создаём горизонтальную панель кнопок управления арендой
        HBox buttons = new HBox(10);
        // Наполняем панель кнопками в зависимости от роли пользователя
        if (u.role().equals("ADMIN")) {
            // Создаём кнопки активации, завершения и отмены аренды
            Button active = button("Mark active", true),
                   complete = button("Complete", false),
                   cancel = button("Cancel pending", false);
            // Добавляем кнопки на панель
            buttons.getChildren().addAll(active, complete, cancel);
            // Назначаем перевод выбранной аренды в статус ACTIVE
            active.setOnAction(e -> changeRental(list, "ACTIVE", true, reload));
            // Назначаем перевод выбранной аренды в статус COMPLETED
            complete.setOnAction(e -> changeRental(list, "COMPLETED", true, reload));
            // Назначаем перевод выбранной аренды в статус CANCELLED
            cancel.setOnAction(e -> changeRental(list, "CANCELLED", true, reload));
        } else {
            // Для обычного пользователя создаём кнопку отмены бронирования
            Button cancel = button("Cancel pending reservation", false);
            // Добавляем кнопку отмены на панель
            buttons.getChildren().add(cancel);
            // Назначаем отмену выбранной аренды
            cancel.setOnAction(e -> changeRental(list, "CANCELLED", false, reload));
        }
        // Добавляем список и панель кнопок на страницу
        p.getChildren().addAll(list, buttons);
        // Возвращаем готовую страницу аренд
        return p;
    }

    // Изменяем статус выбранной в списке аренды и обновляем отображение
    private void changeRental(ListView<Rental> list, String status, boolean admin, Runnable reload) {
        // Получаем выбранную аренду из списка
        Rental r = list.getSelectionModel().getSelectedItem();
        // Если ничего не выбрано, выходим из метода
        if (r == null) {
            return;
        }
        // Пытаемся обновить статус аренды в базе данных
        try {
            // Передаём идентификатор аренды, текущего пользователя, флаг админа и новый статус
            rentals.setStatus(r.id(), SessionManager.getUser().id(), admin, status);
            // Перезагружаем список аренд
            reload.run();
        } catch (Exception ex) {
            // Показываем ошибку обновления статуса
            error("Could not update rental", ex);
        }
    }

    // =========================================================================
    // Блок: Вкладка пользователей и вкладка аналитики выручки
    // =========================================================================
    // Формируем страницу со списком зарегистрированных пользователей и поиском
    private Node userPage() {
        // Создаём страницу со стандартной шапкой
        VBox p = page("Accounts", "Registered users", "Account access is protected by role.");
        // Создаём поле поиска по логину или email
        TextField search = new TextField();
        // Задаём подсказку для поля поиска
        search.setPromptText("Search username or email");
        // Создаём список пользователей
        ListView<User> list = new ListView<>();
        // Определяем действие загрузки пользователей по тексту поиска
        Runnable reload = () -> {
            // Пытаемся загрузить подходящих пользователей из базы данных
            try {
                // Обновляем элементы списка результатами из UserRepository
                list.setItems(FXCollections.observableArrayList(users.all(search.getText())));
            } catch (Exception ex) {
                // Выводим ошибку загрузки пользователей
                error("Could not load users", ex);
            }
        };
        // Автоматически обновляем список при каждом изменении текста в поиске
        search.textProperty().addListener((o, a, b) -> reload.run());
        // Выполняем начальную загрузку списка пользователей
        reload.run();
        // Добавляем поле поиска и список на страницу
        p.getChildren().addAll(search, list);
        // Возвращаем готовую страницу пользователей
        return p;
    }

    // Формируем страницу аналитики со столбчатой диаграммой доходов по месяцам
    private Node analyticsPage() {
        // Создаём страницу с заголовком раздела аналитики
        VBox p = page("Insights", "Revenue by month", "Monthly totals from completed rentals, grouped by return month.");
        // Пытаемся рассчитать доходы и построить график
        try {
            // Получаем агрегированную выручку по месяцам из сервиса аналитики
            var totals = new AnalyticsService().calculateRevenueByMonth();
            // Если пока нет завершённых аренд, объясняем, как появятся данные
            if (totals.isEmpty()) {
                p.getChildren().add(new Label("No completed rentals yet. Mark rentals completed on the Rentals tab to see monthly revenue."));
                return p;
            }
            // Создаём категориальную ось X для месяцев
            CategoryAxis x = new CategoryAxis();
            // Подписываем ось X
            x.setLabel("Month");
            // Создаём числовую ось Y для сумм дохода
            NumberAxis y = new NumberAxis();
            // Подписываем ось Y
            y.setLabel("Revenue ($)");
            // Создаём столбчатую диаграмму с осями X и Y
            BarChart<String, Number> chart = new BarChart<>(x, y);
            // Задаём заголовок диаграммы
            chart.setTitle("Completed rental revenue");
            // Скрываем легенду диаграммы
            chart.setLegendVisible(false);
            // Создаём серию данных для графика
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            // Добавляем каждую пару "месяц — сумма дохода" в серию графика
            totals.forEach((month, revenue) -> series.getData().add(new XYChart.Data<>(month.toString(), revenue)));
            // Передаём серию данных в диаграмму
            chart.getData().add(series);
            // Задаём предпочтительную высоту графика
            chart.setPrefHeight(420);
            // Добавляем график на страницу
            p.getChildren().add(chart);
        } catch (Exception e) {
            // В случае ошибки выводим сообщение вместо графика
            p.getChildren().add(new Label("Revenue data could not be loaded: " + e.getMessage()));
        }
        // Возвращаем готовую страницу аналитики
        return p;
    }

    // =========================================================================
    // Блок: Диалоговые уведомления и точка входа main
    // =========================================================================
    // Показываем модальное окно с сообщением об ошибке
    private void error(String title, Exception e) {
        // Создаём диалог ошибки с текстом исключения или стандартным текстом
        Alert a = new Alert(Alert.AlertType.ERROR, e.getMessage() == null ? "Please try again." : e.getMessage());
        // Устанавливаем заголовок шапки диалога
        a.setHeaderText(title);
        // Отображаем диалог и ждём закрытия пользователем
        a.showAndWait();
    }

    // Показываем модальное информационное сообщение
    private void info(String s) {
        // Создаём информационный диалог с кнопкой OK и ждём закрытия
        new Alert(Alert.AlertType.INFORMATION, s, ButtonType.OK).showAndWait();
    }

    // Стандартная точка входа Java-приложения
    public static void main(String[] args) {
        // Запускаем жизненный цикл JavaFX-приложения
        launch(args);
    }
}
