# Полный разбор работы функций DriveRent на реальном коде

Этот файл дополняет `README.md`. Здесь каждая ключевая функция приложения разобрана **от нажатия кнопки в интерфейсе (FXML) до SQL-запроса в SQLite и обновления экрана** — с **полным рабочим кодом** из проекта и подробным объяснением каждого шага.

Используйте этот файл, чтобы на экзамене или защите уверенно открыть любой нужный метод и объяснить преподавателю, как именно он работает.

---

## Содержание

1. [Функция 1: Регистрация нового пользователя](#функция-1-регистрация-нового-пользователя)
2. [Функция 2: Вход в систему (аутентификация) и переход в дашборд](#функция-2-вход-в-систему-аутентификация-и-переход-в-дашборд)
3. [Функция 3: Каталог, фильтрация автомобилей и отрисовка карточек](#функция-3-каталог-фильтрация-автомобилей-и-отрисовка-карточек)
4. [Функция 4: Оформление аренды автомобиля (транзакция и защита от наложений)](#функция-4-оформление-аренды-автомобиля-транзакция-и-защита-от-наложений)
5. [Функция 5: Пауза, возобновление и отмена аренды](#функция-5-пауза-возобновление-и-отмена-аренды)
6. [Функция 6: Добавление/редактирование авто с фото и безопасное удаление](#функция-6-добавлениередактирование-авто-с-фото-и-безопасное-удаление)
7. [Функция 7: Расчёт выручки по месяцам (Stream API + BarChart)](#функция-7-расчёт-выручки-по-месяцам-stream-api--barchart)
8. [Функция 8: Переключение экранов в дашборде и глобальные стили](#функция-8-переключение-экранов-в-дашборде-и-глобальные-стили)

---

## Функция 1: Регистрация нового пользователя

### Цепочка вызовов
```text
register.fxml (кнопка "Create account")
  └─► RegisterController.register()
        ├─► ValidationUtil.validEmail()
        └─► UserRepository.register()
              ├─► PasswordUtil.hash() ─► PasswordUtil.derive()
              └─► DatabaseConfig.connect() ─► SQL INSERT INTO users
```

### Шаг 1. Кнопка и поля ввода в `src/main/resources/fxml/register.fxml`
```xml
<TextField fx:id="username"/>
<TextField fx:id="email"/>
<PasswordField fx:id="password" promptText="At least 8 characters"/>
<PasswordField fx:id="confirm"/>
<Label fx:id="message" styleClass="error" wrapText="true"/>
<Button text="Create account" onAction="#register" styleClass="primary" maxWidth="Infinity"/>
```
**Как это работает:**
- `fx:id` связывает элементы разметки с полями в `RegisterController`, помеченными `@FXML`.
- `onAction="#register"` говорит JavaFX вызвать метод `register()` контроллера при клике на кнопку.

### Шаг 2. Валидация формы в `RegisterController.java`
```java
@FXML
private void register() {
    String n = username.getText().trim(), e = email.getText().trim();
    if (n.isBlank() || e.isBlank() || password.getText().isBlank() || confirm.getText().isBlank()) {
        message.setText("Please complete every field.");
        return;
    }
    if (!ValidationUtil.validEmail(e)) {
        message.setText("Enter a valid email address.");
        return;
    }
    if (password.getText().length() < 8) {
        message.setText("Password must contain at least 8 characters.");
        return;
    }
    if (!password.getText().equals(confirm.getText())) {
        message.setText("Passwords do not match.");
        return;
    }
    try {
        users.register(n, e, password.getText().toCharArray());
        new Alert(Alert.AlertType.INFORMATION, "Account created. You can sign in now.").showAndWait();
        Main.showFXML("login.fxml");
    } catch (Exception ex) {
        message.setText(
            ex.getMessage() != null && ex.getMessage().contains("UNIQUE")
                ? "That username or email is already registered."
                : "Registration failed: " + ex.getMessage()
        );
    }
}
```
**Подробное объяснение:**
1. `.trim()` убирает случайные пробелы по краям логина и email.
2. Последовательно выполняются 4 проверки (принцип *early return* — выходим сразу при первой ошибке, не вкладывая глубокие `if/else`):
   - ни одно поле не должно быть пустым (`isBlank()`);
   - email должен соответствовать регулярному выражению из `ValidationUtil.validEmail(e)`:
     ```java
     public static boolean validEmail(String s) {
         return s != null && s.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
     }
     ```
   - пароль минимум 8 символов;
   - пароль и подтверждение совпадают.
3. Пароль передаётся в `users.register(...)` в виде массива символов `char[]` (а не `String`), чтобы криптографический слой мог затереть его в памяти.
4. Если логин или email уже есть в таблице `users`, SQLite выбросит `SQLException` с текстом `UNIQUE constraint failed`, и `catch` покажет пользователю понятное сообщение.

### Шаг 3. Хеширование пароля в `PasswordUtil.java`
```java
private static final int ITERATIONS = 210_000, BITS = 256;

public static byte[][] hash(char[] password) {
    try {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return new byte[][] { derive(password, salt), salt };
    } catch (GeneralSecurityException e) {
        throw new IllegalStateException("Password hashing is unavailable", e);
    }
}

private static byte[] derive(char[] p, byte[] salt) throws GeneralSecurityException {
    PBEKeySpec spec = new PBEKeySpec(p, salt, ITERATIONS, BITS);
    try {
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
    } finally {
        spec.clearPassword();
    }
}
```
**Подробное объяснение:**
- `SecureRandom` создаёт 16 криптостойких случайных байт (`salt`).
- `PBKDF2WithHmacSHA256` прогоняет пароль + соль через 210 000 итераций и получает 256-битный ключ (32 байта).
- В `finally` вызывается `spec.clearPassword()`, очищая пароль из объекта спецификации.
- Метод `hash()` возвращает массив из двух байтовых массивов: `h[0]` — сам хеш, `h[1]` — соль.

### Шаг 4. Запись нового пользователя в БД (`UserRepository.java`)
```java
public void register(String username, String email, char[] password) throws SQLException {
    if (username == null || username.isBlank()
        || email == null || !ValidationUtil.validEmail(email)
        || password == null || password.length < 8) {
        throw new SQLException("Username, valid email, and a password of at least 8 characters are required.");
    }
    byte[][] h = PasswordUtil.hash(password);
    try (Connection c = DatabaseConfig.connect();
         PreparedStatement p = c.prepareStatement(
             "INSERT INTO users(username,email,password_hash,password_salt,role,created_at) VALUES(?,?,?,?,?,?)"
         )) {
        p.setString(1, username.trim());
        p.setString(2, email.trim());
        p.setString(3, Base64.getEncoder().encodeToString(h[0]));
        p.setString(4, Base64.getEncoder().encodeToString(h[1]));
        p.setString(5, "USER");
        p.setString(6, java.time.LocalDateTime.now().toString());
        p.executeUpdate();
    }
}
```
**Подробное объяснение:**
- Репозиторий **дублирует валидацию** на случай, если его вызовут мимо UI.
- Байты хеша и соли кодируются в строки Base64, чтобы удобно хранить их в `TEXT`-колонках SQLite.
- Роль **жёстко прошита** как `"USER"` — клиент никак не может подменить её на `"ADMIN"`.
- `try-with-resources` автоматически закрывает `PreparedStatement` и `Connection`.

---

## Функция 2: Вход в систему (аутентификация) и переход в дашборд

### Цепочка вызовов
```text
login.fxml (кнопка "Sign in" или Enter в PasswordField)
  └─► LoginController.login()
        ├─► UserRepository.authenticate() ─► PasswordUtil.verify()
        ├─► SessionManager.login(u)
        ├─► (опционально) UserRepository.changePassword() для временного пароля ADMIN
        └─► Main.goDashboard() ─► Main.showFXML("admin-dashboard.fxml" / "user-dashboard.fxml")
```

### Шаг 1. Проверка логина/email и пароля в `UserRepository.java`
```java
public User authenticate(String identity, char[] password) throws SQLException {
    String q = "SELECT id,username,email,role,created_at,password_hash,password_salt FROM users WHERE username=? OR email=?";
    try (Connection c = DatabaseConfig.connect(); PreparedStatement p = c.prepareStatement(q)) {
        p.setString(1, identity);
        p.setString(2, identity);
        try (ResultSet r = p.executeQuery()) {
            if (!r.next()) {
                return null;
            }
            boolean ok = PasswordUtil.verify(
                password,
                Base64.getDecoder().decode(r.getString(6)),
                Base64.getDecoder().decode(r.getString(7))
            );
            return ok
                ? new User(r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5))
                : null;
        }
    }
}
```
И проверка в `PasswordUtil.java`:
```java
public static boolean verify(char[] password, byte[] expected, byte[] salt) {
    try {
        return MessageDigest.isEqual(expected, derive(password, salt));
    } catch (GeneralSecurityException e) {
        throw new IllegalStateException("Password verification failed", e);
    }
}
```
**Подробное объяснение:**
- Пользователь может ввести **либо username, либо email** — оба проверяются в `WHERE username=? OR email=?`.
- Если запись не найдена (`!r.next()`), возвращается `null`.
- Если найдена — берём сохранённые `password_hash` (колонка 6) и `password_salt` (колонка 7), декодируем из Base64 и заново вычисляем `derive(password, salt)`.
- `MessageDigest.isEqual` сравнивает массивы за постоянное время (защита от timing-атак).
- Если всё верно, создаётся неизменяемый `record User` (без хеша и соли!).

### Шаг 2. Обработка входа в `LoginController.java`
```java
@FXML
private void login() {
    try {
        User u = users.authenticate(identity.getText().trim(), password.getText().toCharArray());
        if (u == null) {
            message.setText("Those sign-in details did not match.");
            return;
        }
        SessionManager.login(u);
        if (u.role().equals("ADMIN") && password.getText().equals("ChangeMe123!")) {
            TextInputDialog d = new TextInputDialog();
            d.setTitle("Update temporary password");
            d.setHeaderText("Set a new administrator password");
            d.setContentText("New password (8+ characters):");
            d.showAndWait().ifPresent(s -> {
                if (s.length() >= 8) {
                    try {
                        users.changePassword(u.id(), s.toCharArray());
                    } catch (Exception ex) {
                        message.setText("Password update failed: " + ex.getMessage());
                    }
                }
            });
        }
        Main.goDashboard();
    } catch (Exception e) {
        message.setText("Sign in failed: " + e.getMessage());
    }
}
```
### Шаг 3. Сохранение сессии и выбор экрана (`SessionManager.java` и `Main.java`)
```java
// SessionManager.java
public static void login(User user) {
    current = user;
}
public static boolean hasRole(String role) {
    return current != null && current.role().equals(role);
}

// Main.java
public static void goDashboard() {
    showFXML(SessionManager.hasRole("ADMIN") ? "admin-dashboard.fxml" : "user-dashboard.fxml");
}
```
**Подробное объяснение:**
- Обратите внимание: при ошибке входа выводится единое сообщение `"Those sign-in details did not match."` — приложение намеренно не подсказывает злоумышленнику, что именно неверно (логин или пароль).
- После `SessionManager.login(u)` все остальные классы приложения узнают текущего пользователя через `SessionManager.getUser()` и его роль через `SessionManager.hasRole("ADMIN")`.
- Если вошёл администратор с дефолтным паролем `ChangeMe123!`, предлагается сразу сменить пароль.

---

## Функция 3: Каталог, фильтрация автомобилей и отрисовка карточек

### Цепочка вызовов
```text
cars.fxml (инициализация / кнопка "Apply filters")
  ├─► CarsController.initialize() ─► Ui.carCell() ─► Ui.carThumb() ─► CarImage.display()
  └─► CarsController.filter()
        └─► CarService.filterCars(category, min, max)
              └─► CarRepository.all("") или CarRepository.available()
```

### Шаг 1. Настройка экрана и биндингов в `CarsController.java`
```java
@FXML
private void initialize() {
    boolean admin = SessionManager.hasRole("ADMIN");
    addButton.setVisible(admin);
    addButton.setManaged(admin);
    editButton.setVisible(admin);
    editButton.setManaged(admin);
    deleteButton.setVisible(admin);
    deleteButton.setManaged(admin);
    carList.setCellFactory(v -> Ui.carCell());
    for (Button b : new Button[] { rentButton, detailsButton, editButton, deleteButton }) {
        b.disableProperty().bind(carList.getSelectionModel().selectedItemProperty().isNull());
    }
    carList.setPlaceholder(Ui.empty("No vehicles match your search."));
    reload();
}
```
**Подробное объяснение:**
- Для клиента кнопки добавления/правки/удаления полностью убираются из видимости и из раскладки (`setVisible(false)` + `setManaged(false)`).
- Цикл `for` связывает свойство `disable` четырёх кнопок с состоянием выделения в `carList`: пока ничего не выделено (`isNull()`), кнопки неактивны.

### Шаг 2. Применение фильтров (`CarsController.filter()` + `CarService.filterCars()`)
```java
// CarsController.java
@FXML
private void filter() {
    try {
        double min = minPrice.getText().isBlank() ? 0 : Double.parseDouble(minPrice.getText());
        double max = maxPrice.getText().isBlank() ? Double.MAX_VALUE : Double.parseDouble(maxPrice.getText());
        carList.setItems(FXCollections.observableArrayList(service.filterCars(category.getValue(), min, max)));
    } catch (UnsupportedOperationException e) {
        new Alert(
            Alert.AlertType.INFORMATION,
            "Advanced filtering is a student task. Complete CarService.filterCars() as described in STUDENT_TASKS.md."
        ).showAndWait();
    } catch (Exception e) {
        alert("Enter valid price limits", e);
    }
}
```
```java
// CarService.java
public List<Car> filterCars(String category, double minPrice, double maxPrice) throws SQLException {
    if (!Double.isFinite(minPrice) || minPrice < 0 || Double.isNaN(maxPrice) || maxPrice < minPrice) {
        throw new IllegalArgumentException("Price limits are invalid.");
    }
    String selected = category == null || category.isBlank() ? null : category.trim();
    List<Car> cars = SessionManager.hasRole("ADMIN") ? repo.all("") : repo.available();
    return cars.stream()
        .filter(car -> selected == null || car.category().equalsIgnoreCase(selected))
        .filter(car -> car.pricePerDay() >= minPrice && car.pricePerDay() <= maxPrice)
        .toList();
}
```
**Подробное объяснение:**
- Если поля `minPrice` или `maxPrice` оставлены пустыми, подставляются значения по умолчанию `0` и `Double.MAX_VALUE`.
- `CarService.filterCars()` проверяет математическую корректность границ (например, если `minPrice > maxPrice` или введено отрицательное число, выбросится `IllegalArgumentException`).
- Далее Stream API в 2 чистых фильтра отбирает подходящие машины: сначала по категории (без учёта регистра — `equalsIgnoreCase`), затем по диапазону суточной цены.

### Шаг 3. Как рисуется красивая строка автомобиля (`Ui.java` + `CarImage.java`)
```java
// Ui.java
static ListCell<Car> carCell() {
    return new ListCell<>() {
        @Override
        protected void updateItem(Car c, boolean empty) {
            super.updateItem(c, empty);
            setText(null);
            if (empty || c == null) {
                setGraphic(null);
                return;
            }
            VBox text = new VBox(
                4,
                label(c.brand() + " " + c.model(), "row-title-lg"),
                label(c.category() + "   \u00B7   " + c.year(), "row-meta")
            );
            text.setAlignment(Pos.CENTER_LEFT);
            VBox price = new VBox(
                1,
                label(String.format("$%.0f", c.pricePerDay()), "row-price-lg"),
                label("per day", "row-meta")
            );
            price.setAlignment(Pos.CENTER_RIGHT);
            price.setMinWidth(80);
            HBox row = new HBox(18, carThumb(c, 128, 80), text, spacer(), price, pill(c.status()));
            row.setAlignment(Pos.CENTER_LEFT);
            setGraphic(row);
        }
    };
}
```
```java
// CarImage.java
static boolean display(Car car, ImageView view) {
    view.setPreserveRatio(true);
    view.setSmooth(true);
    view.setImage(null);
    String path = car.imagePath();
    if (path == null || path.isBlank()) {
        return false;
    }
    try {
        Image image = path.startsWith("http://") || path.startsWith("https://")
            ? new Image(path, false)
            : new Image(new File(path).toURI().toString(), false);
        if (!image.isError()) {
            view.setImage(image);
            return true;
        }
    } catch (Exception ignored) {
    }
    return false;
}
```
**Подробное объяснение:**
- Вместо обычного текста `ListCell` рендерит целый горизонтальный макет `HBox`: слева миниатюра 128×80 (`carThumb`), затем марка/модель/год, затем гибкий `spacer()`, затем цена справа и цветной бейдж статуса (`pill`).
- `CarImage.display()` умеет загружать картинки и по сетевому URL (`http://`, `https://`), и с локального диска (`new File(path).toURI().toString()`). Если файл не найден — возвращает `false`, и `carThumb()` показывает векторный силуэт `carGlyph()`.

---

## Функция 4: Оформление аренды автомобиля (транзакция и защита от наложений)

### Цепочка вызовов
```text
cars.fxml (кнопка "Rent selected")
  └─► CarsController.reserve()
        ├─► Диалог выбора дат (DatePicker)
        ├─► Расчёт количества дней и суммы
        ├─► RentalRepository.create()  ◄── ТРАНЗАКЦИЯ SQLite
        │     1. Проверка прав пользователя и валидация дат
        │     2. setAutoCommit(false)
        │     3. Write-lock: UPDATE cars SET status=status WHERE id=?
        │     4. Проверка status == 'AVAILABLE' и чтение price_per_day
        │     5. Проверка пересечений дат (SELECT 1 FROM rentals ...)
        │     6. Пересчёт и сверка total_price
        │     7. INSERT INTO rentals (..., 'ACTIVE', ...)
        │     8. commit()  (или rollback() при любой ошибке)
        └─► MyRentalsController.refreshCurrent()
```

### Шаг 1. Диалог выбора дат в `CarsController.java`
```java
@FXML
private void reserve() {
    Car c = carList.getSelectionModel().getSelectedItem();
    if (c == null) {
        return;
    }
    Dialog<ButtonType> d = new Dialog<>();
    d.setTitle("Rent " + c.model());
    DatePicker from = new DatePicker(LocalDate.now()), to = new DatePicker(LocalDate.now().plusDays(1));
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
    d.getDialogPane().getButtonTypes().addAll(
        new ButtonType("Rent car now", ButtonBar.ButtonData.OK_DONE),
        ButtonType.CANCEL
    );
    d.showAndWait().ifPresent(b -> {
        if (b.getButtonData() != ButtonBar.ButtonData.OK_DONE) {
            return;
        }
        try {
            if (from.getValue() == null || to.getValue() == null
                || from.getValue().isBefore(LocalDate.now())
                || !to.getValue().isAfter(from.getValue())) {
                throw new IllegalArgumentException(
                    "Choose a start date today or later and a return date after it."
                );
            }
            long days = java.time.temporal.ChronoUnit.DAYS.between(from.getValue(), to.getValue());
            rentals.create(
                SessionManager.getUser().id(),
                c.id(),
                from.getValue().toString(),
                to.getValue().toString(),
                days * c.pricePerDay()
            );
            MyRentalsController.refreshCurrent();
            new Alert(
                Alert.AlertType.INFORMATION,
                "Car rented successfully. It now appears in My rentals as ACTIVE."
            ).showAndWait();
        } catch (Exception e) {
            alert("Could not rent this car", e);
        }
    });
}
```

### Шаг 2. Полный транзакционный метод `RentalRepository.create()`
```java
public void create(int uid, int cid, String start, String end, double total) throws SQLException {
    if (!SessionManager.isLoggedIn() || (!SessionManager.hasRole("ADMIN") && SessionManager.getUser().id() != uid)) {
        throw new SQLException("You may only create a reservation for your account.");
    }
    java.time.LocalDate from, to;
    try {
        from = java.time.LocalDate.parse(start);
        to = java.time.LocalDate.parse(end);
    } catch (Exception e) {
        throw new SQLException("Rental dates are invalid.", e);
    }
    if (!to.isAfter(from) || from.isBefore(java.time.LocalDate.now())) {
        throw new SQLException("Rental dates are invalid.");
    }
    try (Connection c = DatabaseConfig.connect()) {
        c.setAutoCommit(false);
        try {
            // 1. Блокируем запись автомобиля до проверки пересечений
            try (PreparedStatement lock = c.prepareStatement("UPDATE cars SET status=status WHERE id=?")) {
                lock.setInt(1, cid);
                if (lock.executeUpdate() == 0) {
                    throw new SQLException("This car is no longer available.");
                }
            }
            // 2. Проверяем, что машина в статусе AVAILABLE, и читаем актуальную цену
            double daily;
            try (PreparedStatement available = c.prepareStatement("SELECT status,price_per_day FROM cars WHERE id=?")) {
                available.setInt(1, cid);
                try (ResultSet r = available.executeQuery()) {
                    if (!r.next() || !"AVAILABLE".equals(r.getString(1))) {
                        throw new SQLException("This car is no longer available.");
                    }
                    daily = r.getDouble(2);
                }
            }
            // 3. Проверяем пересечения дат с существующими бронями
            try (PreparedStatement conflict = c.prepareStatement(
                "SELECT 1 FROM rentals WHERE car_id=? AND status IN ('PENDING','ACTIVE','PAUSED') AND start_date < ? AND end_date > ? LIMIT 1"
            )) {
                conflict.setInt(1, cid);
                conflict.setString(2, end.toString());
                conflict.setString(3, start.toString());
                try (ResultSet r = conflict.executeQuery()) {
                    if (r.next()) {
                        throw new SQLException("This car is already reserved for some of those dates.");
                    }
                }
            }
            // 4. Пересчитываем и сверяем итоговую стоимость
            double expected = java.time.temporal.ChronoUnit.DAYS.between(from, to) * daily;
            if (!Double.isFinite(total) || Math.abs(expected - total) > 0.01) {
                throw new SQLException("Rental total does not match the car rate and dates.");
            }
            // 5. Сохраняем новую активную аренду
            try (PreparedStatement p = c.prepareStatement(
                "INSERT INTO rentals(user_id,car_id,start_date,end_date,total_price,status,created_at) VALUES(?,?,?,?,?,'ACTIVE',?)"
            )) {
                p.setInt(1, uid);
                p.setInt(2, cid);
                p.setString(3, from.toString());
                p.setString(4, to.toString());
                p.setDouble(5, expected);
                p.setString(6, java.time.LocalDateTime.now().toString());
                p.executeUpdate();
            }
            c.commit();
        } catch (SQLException e) {
            c.rollback();
            throw e;
        }
    }
}
```
**Пример работы проверки пересечений дат:**
Пусть машина уже забронирована с `2026-12-20` по `2026-12-25` (`start_date = 2026-12-20`, `end_date = 2026-12-25`).
- Попытка забронировать `2026-12-23` → `2026-12-27`:
  `2026-12-20 < 2026-12-27` (истина) **И** `2026-12-25 > 2026-12-23` (истина) → **КОНФЛИКТ! Бронь отклонена.**
- Попытка забронировать `2026-12-25` → `2026-12-28`:
  `2026-12-20 < 2026-12-28` (истина) **И** `2026-12-25 > 2026-12-25` (ЛОЖЬ!) → **Конфликта нет! Машину можно забрать в день возврата предыдущим клиентом.**

---

## Функция 5: Пауза, возобновление и отмена аренды

### Цепочка вызовов
```text
my-rentals.fxml (кнопки Resume / Pause / Cancel)
  └─► MyRentalsController.pause() / resume() / cancel()
        └─► MyRentalsController.change(status)
              └─► RentalRepository.setStatus(rentalId, actorId, false, status)
                    └─► SQL UPDATE с проверкой владельца и допустимого перехода
```

### Шаг 1. Автоматическое управление доступностью кнопок (`MyRentalsController.java`)
```java
private void updateActions(Rental r) {
    if (pauseButton == null) {
        return;
    }
    pauseButton.setDisable(r == null || !r.status().equals("ACTIVE"));
    resumeButton.setDisable(r == null || !r.status().equals("PAUSED"));
    cancelButton.setDisable(
        r == null || !(r.status().equals("PENDING") || r.status().equals("ACTIVE") || r.status().equals("PAUSED"))
    );
}

@FXML private void pause()  { change("PAUSED"); }
@FXML private void resume() { change("ACTIVE"); }
@FXML private void cancel() { change("CANCELLED"); }

private void change(String status) {
    Rental r = rentals.getSelectionModel().getSelectedItem();
    if (r == null) {
        return;
    }
    try {
        new RentalRepository().setStatus(r.id(), SessionManager.getUser().id(), false, status);
        reload();
    } catch (Exception e) {
        new Alert(Alert.AlertType.ERROR, "Could not update rental: " + e.getMessage()).showAndWait();
    }
}
```
### Шаг 2. Проверка прав и атомарный переход статуса в `RentalRepository.java`
```java
public void setStatus(int rentalId, int actorId, boolean admin, String status) throws SQLException {
    if (admin != SessionManager.hasRole("ADMIN")) {
        throw new SQLException("Role check failed.");
    }
    if (admin) {
        if (!Set.of("ACTIVE", "PAUSED", "COMPLETED", "CANCELLED", "PENDING").contains(status)) {
            throw new SQLException("Unsupported rental status.");
        }
    } else {
        if (!SessionManager.isLoggedIn() || SessionManager.getUser().id() != actorId) {
            throw new SQLException("You may only change your own rentals.");
        }
        if (!Set.of("ACTIVE", "PAUSED", "CANCELLED").contains(status)) {
            throw new SQLException("Unsupported rental action.");
        }
    }
    String q = admin
        ? "UPDATE rentals SET status=? WHERE id=?"
        : "UPDATE rentals SET status=? WHERE id=? AND user_id=? AND ((?='PAUSED' AND status='ACTIVE') OR (?='ACTIVE' AND status='PAUSED') OR (?='CANCELLED' AND status IN ('PENDING','ACTIVE','PAUSED')))";
    try (Connection c = DatabaseConfig.connect(); PreparedStatement p = c.prepareStatement(q)) {
        if (admin) {
            p.setString(1, status);
            p.setInt(2, rentalId);
        } else {
            p.setString(1, status);
            p.setInt(2, rentalId);
            p.setInt(3, actorId);
            p.setString(4, status);
            p.setString(5, status);
            p.setString(6, status);
        }
        if (p.executeUpdate() == 0) {
            throw new SQLException("Rental could not be changed. Check its status and permissions.");
        }
    }
}
```
**Таблица допустимых переходов для обычного клиента:**
| Текущий статус | Можно перевести в | Нельзя перевести в |
|---|---|---|
| `PENDING` | `CANCELLED` | `ACTIVE`, `PAUSED`, `COMPLETED` |
| `ACTIVE` | `PAUSED`, `CANCELLED` | `COMPLETED` |
| `PAUSED` | `ACTIVE`, `CANCELLED` | `COMPLETED` |
| `COMPLETED` / `CANCELLED` | *(ничего — терминальные статусы)* | любые |

---

## Функция 6: Добавление/редактирование авто с фото и безопасное удаление

### Цепочка вызовов
```text
CarsController.add() / edit()
  └─► car-form.fxml (CarFormController)
        ├─► initialize()  — подставляет поля при редактировании
        ├─► chooseImage() — копирует фото в resources/images/cars/<UUID>.<ext>
        └─► save()        — валидирует поля ─► CarRepository.save() (INSERT или UPDATE) ─► refresh.run()
```

### Шаг 1. Копирование фотографии и сохранение в `CarFormController.java`
```java
@FXML
private void chooseImage() {
    FileChooser chooser = new FileChooser();
    chooser.setTitle("Choose car photograph");
    chooser.getExtensionFilters().add(
        new FileChooser.ExtensionFilter("Image files", "*.png", "*.jpg", "*.jpeg", "*.webp")
    );
    File f = chooser.showOpenDialog(brand.getScene().getWindow());
    if (f != null) {
        try {
            java.nio.file.Path dir = java.nio.file.Path.of("resources", "images", "cars");
            java.nio.file.Files.createDirectories(dir);
            String ext = f.getName().contains(".") ? f.getName().substring(f.getName().lastIndexOf('.')) : ".jpg";
            java.nio.file.Path dest = dir.resolve(java.util.UUID.randomUUID() + ext);
            java.nio.file.Files.copy(f.toPath(), dest);
            imagePath.setText(dest.toAbsolutePath().toString());
        } catch (Exception e) {
            message.setText("Could not copy the photograph: " + e.getMessage());
        }
    }
}

@FXML
private void save() {
    try {
        if (brand.getText().isBlank() || model.getText().isBlank() || category.getText().isBlank()) {
            throw new IllegalArgumentException("Brand, model and category are required.");
        }
        int y = Integer.parseInt(year.getText());
        double p = Double.parseDouble(price.getText());
        if (y < 1900 || y > 2100 || p <= 0) {
            throw new IllegalArgumentException("Enter a valid year and a price above zero.");
        }
        String b = brand.getText().trim(), m = model.getText().trim();
        Car car = new Car(
            editing == null ? 0 : editing.id(),
            b + " " + m,
            b,
            m,
            category.getText().trim(),
            y,
            p,
            description.getText(),
            imagePath.getText(),
            editing == null ? "AVAILABLE" : editing.status()
        );
        new CarRepository().save(car);
        if (refresh != null) {
            refresh.run();
        }
        editing = null;
        ((Stage) brand.getScene().getWindow()).close();
    } catch (Exception e) {
        message.setText(e.getMessage() == null ? "Could not save car." : e.getMessage());
    }
}
```

### Шаг 2. Единый метод `save()` (INSERT/UPDATE) и защищённый `delete()` в `CarRepository.java`
```java
public void save(Car x) throws SQLException {
    requireAdmin();
    if (x == null
        || x.brand() == null || x.brand().isBlank()
        || x.model() == null || x.model().isBlank()
        || x.category() == null || x.category().isBlank()
        || x.year() < 1900 || x.year() > 2100
        || !Double.isFinite(x.pricePerDay()) || x.pricePerDay() <= 0
        || x.status() == null || !Set.of("AVAILABLE", "RENTED", "MAINTENANCE").contains(x.status())) {
        throw new SQLException("Car details are invalid.");
    }
    String q = x.id() == 0
        ? "INSERT INTO cars(name,brand,model,category,year,price_per_day,description,image_path,status) VALUES(?,?,?,?,?,?,?,?,?)"
        : "UPDATE cars SET name=?,brand=?,model=?,category=?,year=?,price_per_day=?,description=?,image_path=?,status=? WHERE id=?";
    try (Connection c = DatabaseConfig.connect(); PreparedStatement p = c.prepareStatement(q)) {
        int i = 1;
        p.setString(i++, x.name());
        p.setString(i++, x.brand());
        p.setString(i++, x.model());
        p.setString(i++, x.category());
        p.setInt(i++, x.year());
        p.setDouble(i++, x.pricePerDay());
        p.setString(i++, x.description());
        p.setString(i++, x.imagePath());
        p.setString(i++, x.status());
        if (x.id() != 0) {
            p.setInt(i, x.id());
        }
        p.executeUpdate();
    }
}

public void delete(int id) throws SQLException {
    requireAdmin();
    try (Connection c = DatabaseConfig.connect();
         PreparedStatement check = c.prepareStatement(
             "SELECT COUNT(*) FROM rentals WHERE car_id=? AND status IN ('ACTIVE','PAUSED','PENDING')"
         )) {
        check.setInt(1, id);
        try (ResultSet r = check.executeQuery()) {
            if (r.next() && r.getInt(1) > 0) {
                throw new SQLException("This car has pending, active or paused rentals and cannot be deleted.");
            }
        }
    }
    try (Connection c = DatabaseConfig.connect();
         PreparedStatement p = c.prepareStatement("DELETE FROM cars WHERE id=?")) {
        p.setInt(1, id);
        p.executeUpdate();
    }
}
```
**Подробное объяснение:**
- Один метод `CarRepository.save(Car)` обслуживает оба режима: если `x.id() == 0`, выполняется `INSERT`, иначе — `UPDATE ... WHERE id = ?`.
- Генерация имени картинки через `UUID.randomUUID()` гарантирует, что две загруженные фотографии с одинаковым именем `car.jpg` никогда не перезапишут друг друга.
- После сохранения вызывается `refresh.run()` (колбэк из `CarsController`), который мгновенно обновляет список автомобилей в родительском окне.

---

## Функция 7: Расчёт выручки по месяцам (Stream API + BarChart)

### Полный код в `AnalyticsService.java`
```java
public Map<YearMonth, Double> calculateRevenueByMonth() {
    List<String[]> completed = new ArrayList<>();
    try (Connection c = DatabaseConfig.connect();
         PreparedStatement p = c.prepareStatement(
             "SELECT end_date,total_price FROM rentals WHERE status='COMPLETED' ORDER BY end_date"
         );
         ResultSet r = p.executeQuery()) {
        while (r.next()) {
            completed.add(new String[] { r.getString("end_date"), Double.toString(r.getDouble("total_price")) });
        }
    } catch (SQLException e) {
        throw new IllegalStateException("Could not load completed rental revenue.", e);
    }
    return completed.stream().collect(
        Collectors.groupingBy(
            row -> YearMonth.from(java.time.LocalDate.parse(row[0])),
            TreeMap::new,
            Collectors.summingDouble(row -> Double.parseDouble(row[1]))
        )
    );
}
```
### Построение столбчатой диаграммы в `Main.analyticsPage()`
```java
var totals = new AnalyticsService().calculateRevenueByMonth();
CategoryAxis x = new CategoryAxis();
x.setLabel("Month");
NumberAxis y = new NumberAxis();
y.setLabel("Revenue ($)");
BarChart<String, Number> chart = new BarChart<>(x, y);
chart.setTitle("Completed rental revenue");
chart.setLegendVisible(false);
XYChart.Series<String, Number> series = new XYChart.Series<>();
totals.forEach((month, revenue) -> series.getData().add(new XYChart.Data<>(month.toString(), revenue)));
chart.getData().add(series);
```
**Подробное объяснение:**
1. В расчёт попадают **только** завершённые аренды (`status = 'COMPLETED'`), потому что отменённые или незавершённые бронирования нельзя считать подтверждённой выручкой.
2. Даты возврата (`"2026-12-18"`) преобразуются в `LocalDate`, а затем в `YearMonth` (`"2026-12"`).
3. `TreeMap::new` автоматически сортирует ключи `YearMonth` в хронологическом порядке (январь → февраль → ...).
4. `Collectors.summingDouble(...)` суммирует `total_price` всех аренд за один и тот же месяц.
5. `totals.forEach(...)` наполняет `XYChart.Series` столбцами для графика JavaFX `BarChart`.

---

## Функция 8: Переключение экранов в дашборде и глобальные стили

### Переключение разделов бокового меню (`DashboardController.java`)
```java
nav.selectedToggleProperty().addListener((o, previous, current) -> {
    if (current == null) {
        if (previous != null) {
            previous.setSelected(true);
        }
        return;
    }
    show(Integer.parseInt(String.valueOf(current.getUserData())));
});
show(0);
```
```java
private void show(int index) {
    for (int i = 0; i < views.getChildren().size(); i++) {
        Node n = views.getChildren().get(i);
        boolean on = i == index;
        n.setVisible(on);
        n.setManaged(on);
    }
}
```
**Как это работает:**
- В FXML у каждой кнопки бокового меню записан индекс: `<ToggleButton text="Fleet" toggleGroup="$nav" userData="1" .../>`.
- В `<StackPane fx:id="views">` экраны лежат в том же порядке: индекс `0` — Overview, `1` — `cars.fxml`, `2` — `rentals.fxml` (или `my-rentals.fxml`), и т. д.
- При клике по кнопке слушатель читает её `userData`, переводит в `int` и показывает нужный слой `StackPane`, скрывая остальные.

### Автоматическое применение CSS ко всем окнам и диалогам (`Main.installStyles()`)
```java
private static void installStyles() {
    String css = Main.class.getResource("/style.css").toExternalForm();
    javafx.collections.ListChangeListener<Window> listener = c -> {
        while (c.next()) {
            if (!c.wasAdded()) {
                continue;
            }
            for (Window w : c.getAddedSubList()) {
                if (!(w instanceof Stage)) {
                    continue;
                }
                Runnable apply = () -> {
                    Scene sc = w.getScene();
                    if (sc != null && !sc.getStylesheets().contains(css)) {
                        sc.getStylesheets().add(css);
                    }
                };
                apply.run();
                w.sceneProperty().addListener((o, a, b) -> apply.run());
            }
        }
    };
    Window.getWindows().addListener(listener);
}
```
**Как это работает:**
- `Window.getWindows()` — наблюдаемый список **всех** окон приложения JavaFX.
- Как только в любом месте программы открывается `Alert`, `TextInputDialog`, `Dialog` или новый `Stage`, наш слушатель перехватывает событие добавления и прикрепляет `/style.css` к его сцене (без дублирования благодаря `!sc.getStylesheets().contains(css)`).
- В результате абсолютно все всплывающие окна выглядят в едином фирменном стиле DriveRent.
