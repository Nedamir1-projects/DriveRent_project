// Указываем пакет контроллеров JavaFX
package com.driverent.controllers;

// Импортируем модель автомобиля
import com.driverent.models.Car;
// Импортируем модель аренды
import com.driverent.models.Rental;
// Импортируем модель пользователя
import com.driverent.models.User;
// Импортируем перечисления выравнивания элементов
import javafx.geometry.Pos;
// Импортируем контейнер Group для векторных фигур
import javafx.scene.Group;
// Импортируем базовый класс визуального узла
import javafx.scene.Node;
// Импортируем текстовую метку
import javafx.scene.control.Label;
// Импортируем ячейку списка ListCell
import javafx.scene.control.ListCell;
// Импортируем компонент отображения изображений
import javafx.scene.image.ImageView;
// Импортируем горизонтальный контейнер HBox
import javafx.scene.layout.HBox;
// Импортируем приоритеты растяжения элементов
import javafx.scene.layout.Priority;
// Импортируем базовую область Region для создания гибких разделителей
import javafx.scene.layout.Region;
// Импортируем контейнер наложения StackPane
import javafx.scene.layout.StackPane;
// Импортируем вертикальный контейнер VBox
import javafx.scene.layout.VBox;
// Импортируем класс цвета Color
import javafx.scene.paint.Color;
// Импортируем геометрическую фигуру окружности
import javafx.scene.shape.Circle;
// Импортируем прямоугольник для скруглённой маски миниатюр
import javafx.scene.shape.Rectangle;
// Импортируем векторный контур SVGPath для силуэта автомобиля
import javafx.scene.shape.SVGPath;

// Импортируем класс даты LocalDate для вычисления длительности аренды
import java.time.LocalDate;
// Импортируем единицы времени ChronoUnit для подсчёта количества дней
import java.time.temporal.ChronoUnit;
// Импортируем Locale для регистронезависимого форматирования текста
import java.util.Locale;

// =========================================================================
// Блок: Фабрика повторяющихся элементов интерфейса (Ui)
// =========================================================================
// Небольшие помощники, которые строят строки списков, бейджи статусов и миниатюры машин
final class Ui {

    // -------------------------------------------------------------------------
    // Блок: Приватный конструктор
    // -------------------------------------------------------------------------
    // Запрещаем создание экземпляров утилитарного класса Ui
    private Ui() {
    }

    // =========================================================================
    // Блок: Базовые текстовые метки, бейджи статусов и разделители
    // =========================================================================
    // Создаём текстовую метку с указанным CSS-классом (подставляя пустую строку вместо null)
    static Label label(String text, String styleClass) {
        // Создаём Label с безопасной проверкой текста на null
        Label l = new Label(text == null ? "" : text);
        // Назначаем переданный CSS-класс
        l.getStyleClass().add(styleClass);
        // Возвращаем настроенную метку
        return l;
    }

    // Создаём стандартную метку-заглушку для пустых списков
    static Label empty(String text) {
        // Используем общую фабрику label со стилем empty-text
        return label(text, "empty-text");
    }

    // Создаём небольшой плоский бейдж статуса (например, ACTIVE -> "Active")
    static Label pill(String status) {
        // Приводим статус к нижнему регистру (или пустой строке, если status == null)
        String s = status == null ? "" : status.toLowerCase(Locale.ROOT);
        // Делаем первую букву заглавной для красивого отображения
        String shown = s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
        // Создаём метку с отформатированным названием статуса
        Label l = new Label(shown);
        // Назначаем базовый класс pill и цветовой класс pill-<status>
        l.getStyleClass().addAll("pill", "pill-" + s);
        // Задаём минимальную ширину бейджа 92 пикселя
        l.setMinWidth(92);
        // Задаём предпочтительную ширину бейджа 92 пикселя
        l.setPrefWidth(92);
        // Выравниваем текст внутри бейджа по центру
        l.setAlignment(Pos.CENTER);
        // Возвращаем готовый бейдж
        return l;
    }

    // Создаём гибкий горизонтальный разделитель, растягивающийся на всё свободное место
    private static Region spacer() {
        // Создаём пустой узел Region
        Region r = new Region();
        // Настраиваем максимальный приоритет горизонтального растяжения внутри HBox
        HBox.setHgrow(r, Priority.ALWAYS);
        // Возвращаем разделитель
        return r;
    }

    // Формируем строку периода аренды с указанием количества дней
    private static String period(Rental r) {
        // Пытаемся разобрать даты и вычислить число дней аренды
        try {
            // Считаем количество дней между датой начала и датой окончания
            long days = ChronoUnit.DAYS.between(LocalDate.parse(r.startDate()), LocalDate.parse(r.endDate()));
            // Возвращаем строку вида "startDate → endDate · N day(s)"
            return r.startDate() + "  \u2192  " + r.endDate() + "   \u00B7   " + days + (days == 1 ? " day" : " days");
        } catch (Exception e) {
            // Если даты не удалось разобрать, возвращаем только диапазон без подсчёта дней
            return r.startDate() + "  \u2192  " + r.endDate();
        }
    }

    // =========================================================================
    // Блок: Ячейка списка аренд (rentalCell)
    // =========================================================================
    // Строим одну строку списка аренд: слева номер, авто и даты, справа цена и статус
    static ListCell<Rental> rentalCell(boolean showUser) {
        // Возвращаем анонимную реализацию ListCell<Rental>
        return new ListCell<>() {
            // Обновляем графическое содержимое ячейки при изменении данных или пустоты строки
            @Override
            protected void updateItem(Rental r, boolean empty) {
                // Вызываем базовую реализацию родительского класса
                super.updateItem(r, empty);
                // Сбрасываем текстовое представление, так как рисуем кастомную графику
                setText(null);
                // Если строка пустая или объект равен null, очищаем графику и выходим
                if (empty || r == null) {
                    setGraphic(null);
                    return;
                }
                // Формируем подзаголовок с периодом аренды и (для админа) именем клиента
                String sub = period(r) + (showUser && r.username() != null ? "   \u00B7   " + r.username() : "");
                // Объединяем название автомобиля и мета-информацию в вертикальный блок
                VBox text = new VBox(3, label(r.carName(), "row-title"), label(sub, "row-meta"));
                // Создаём метку с номером аренды
                Label id = label("#" + r.id(), "row-id");
                // Фиксируем минимальную ширину столбца номера
                id.setMinWidth(36);
                // Создаём метку итоговой стоимости аренды
                Label price = label(String.format("$%.2f", r.totalPrice()), "row-price");
                // Фиксируем минимальную ширину столбца цены
                price.setMinWidth(88);
                // Выравниваем цену по правому краю
                price.setAlignment(Pos.CENTER_RIGHT);
                // Собираем всю строку: номер, текст, разделитель, цена и бейдж статуса
                HBox row = new HBox(16, id, text, spacer(), price, pill(r.status()));
                // Выравниваем все элементы строки по вертикальному центру
                row.setAlignment(Pos.CENTER_LEFT);
                // Устанавливаем собранную строку в качестве графики ячейки
                setGraphic(row);
            }
        };
    }

    // =========================================================================
    // Блок: Ячейка списка пользователей (userCell)
    // =========================================================================
    // Строим одну строку аккаунта: круглая буква-аватар, имя и email, дата и бейдж роли
    static ListCell<User> userCell() {
        // Возвращаем анонимную реализацию ListCell<User>
        return new ListCell<>() {
            // Обновляем отображение строки при изменении элемента
            @Override
            protected void updateItem(User u, boolean empty) {
                // Вызываем базовую реализацию ListCell
                super.updateItem(u, empty);
                // Отключаем простой текст ячейки
                setText(null);
                // Если ячейка пустая или пользователь null, убираем графику
                if (empty || u == null) {
                    setGraphic(null);
                    return;
                }
                // Получаем имя пользователя или "?" при его отсутствии
                String name = u.username() == null ? "?" : u.username();
                // Создаём круглый аватар с первой заглавной буквой имени
                Label avatar = label(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT), "avatar");
                // Группируем имя пользователя и его email вертикально
                VBox text = new VBox(3, label(name, "row-title"), label(u.email(), "row-meta"));
                // Извлекаем первые 10 символов даты регистрации (ГГГГ-ММ-ДД) с префиксом "Joined "
                String joined = u.createdAt() == null ? "" : "Joined " + u.createdAt().substring(0, Math.min(10, u.createdAt().length()));
                // Создаём метку даты регистрации
                Label date = label(joined, "row-meta");
                // Задаём минимальную ширину колонки даты
                date.setMinWidth(130);
                // Выравниваем дату по правому краю
                date.setAlignment(Pos.CENTER_RIGHT);
                // Собираем всю строку пользователя: аватар, текст, разделитель, дата и бейдж роли
                HBox row = new HBox(14, avatar, text, spacer(), date, pill(u.role()));
                // Выравниваем элементы по вертикальному центру
                row.setAlignment(Pos.CENTER_LEFT);
                // Применяем собранный контейнер как графику ячейки
                setGraphic(row);
            }
        };
    }

    // =========================================================================
    // Блок: Ячейка списка автомобилей (carCell)
    // =========================================================================
    // Строим одну строку автомобиля: миниатюра, название и детали, суточная цена, статус
    static ListCell<Car> carCell() {
        // Возвращаем анонимную реализацию ListCell<Car>
        return new ListCell<>() {
            // Обновляем содержимое ячейки автомобиля
            @Override
            protected void updateItem(Car c, boolean empty) {
                // Вызываем базовый метод ListCell
                super.updateItem(c, empty);
                // Очищаем стандартный текст ячейки
                setText(null);
                // Для пустой строки сбрасываем графику и выходим
                if (empty || c == null) {
                    setGraphic(null);
                    return;
                }
                // Создаём вертикальный блок с маркой/моделью и категорией/годом выпуска
                VBox text = new VBox(
                    4,
                    label(c.brand() + " " + c.model(), "row-title-lg"),
                    label(c.category() + "   \u00B7   " + c.year(), "row-meta")
                );
                // Выравниваем текстовый блок по вертикальному центру слева
                text.setAlignment(Pos.CENTER_LEFT);
                // Создаём вертикальный блок с крупной ценой и подписью "per day"
                VBox price = new VBox(1, label(String.format("$%.0f", c.pricePerDay()), "row-price-lg"), label("per day", "row-meta"));
                // Выравниваем блок цены по правому краю
                price.setAlignment(Pos.CENTER_RIGHT);
                // Задаём минимальную ширину блока цены
                price.setMinWidth(80);
                // Собираем строку автомобиля: миниатюра 128x80, текст, разделитель, цена и бейдж статуса
                HBox row = new HBox(18, carThumb(c, 128, 80), text, spacer(), price, pill(c.status()));
                // Выравниваем элементы строки по вертикальному центру
                row.setAlignment(Pos.CENTER_LEFT);
                // Назначаем собранную строку графикой ячейки
                setGraphic(row);
            }
        };
    }

    // =========================================================================
    // Блок: Миниатюра автомобиля и векторный силуэт-заглушка
    // =========================================================================
    // Возвращаем контейнер с фотографией автомобиля или векторным силуэтом на подложке
    static Node carThumb(Car c, double w, double h) {
        // Создаём компонент ImageView для фотографии
        ImageView img = new ImageView();
        // Задаём ширину подгонки изображения
        img.setFitWidth(w);
        // Задаём высоту подгонки изображения
        img.setFitHeight(h);
        // Пытаемся загрузить фото автомобиля и запоминаем успешность
        boolean hasPhoto = CarImage.display(c, img);
        // Создаём контейнер-плитку StackPane фиксированного размера
        StackPane tile = new StackPane();
        // Устанавливаем минимальный размер плитки
        tile.setMinSize(w, h);
        // Устанавливаем предпочтительный размер плитки
        tile.setPrefSize(w, h);
        // Устанавливаем максимальный размер плитки
        tile.setMaxSize(w, h);
        // Добавляем CSS-класс thumb для фона и скругления
        tile.getStyleClass().add("thumb");
        // Создаём прямоугольник-маску для обрезки фотографии по скруглённым углам
        Rectangle clip = new Rectangle(w, h);
        // Задаём горизонтальный радиус скругления углов маски
        clip.setArcWidth(10);
        // Задаём вертикальный радиус скругления углов маски
        clip.setArcHeight(10);
        // Применяем маску обрезки к плитке
        tile.setClip(clip);
        // Помещаем в плитку фотографию или векторный силуэт, если фото отсутствует
        tile.getChildren().add(hasPhoto ? img : carGlyph(w * 0.56));
        // Возвращаем готовую миниатюру
        return tile;
    }

    // Рисуем боковой силуэт автомобиля из векторных фигур; width — требуемая ширина в пикселях
    static Node carGlyph(double width) {
        // Задаём цвет кузова автомобиля
        Color body = Color.web("#C3CAC1");
        // Создаём векторный контур кузова автомобиля
        SVGPath shell = new SVGPath();
        // Задаём SVG-координаты очертания кузова
        shell.setContent(
            "M4 28 L4 21 C4 18 6 16.5 9 16 L24 13.5 L33 5.5 C34.5 4.3 36 4 38 4 "
                + "L61 4 C63 4 64.5 4.6 66 6 L75 14 L90 16 C94 16.7 96 18.5 96 21.5 L96 28 Z"
        );
        // Заливаем кузов выбранным цветом
        shell.setFill(body);
        // Создаём векторный контур боковых окон автомобиля
        SVGPath glass = new SVGPath();
        // Задаём SVG-координаты оконного проёма
        glass.setContent("M37 7.5 L59 7.5 L67 14 L30 14 Z");
        // Заливаем окна светлым цветом подложки
        glass.setFill(Color.web("#ECEEE8"));
        // Рисуем переднее колесо (внешний круг)
        Circle w1 = new Circle(25, 29, 8, Color.web("#8F988E"));
        // Рисуем заднее колесо (внешний круг)
        Circle w2 = new Circle(75, 29, 8, Color.web("#8F988E"));
        // Рисуем диск переднего колеса (внутренний круг)
        Circle h1 = new Circle(25, 29, 3, Color.web("#ECEEE8"));
        // Рисуем диск заднего колеса (внутренний круг)
        Circle h2 = new Circle(75, 29, 3, Color.web("#ECEEE8"));
        // Объединяем кузов, стёкла и колёса в единую группу фигур
        Group g = new Group(shell, glass, w1, w2, h1, h2);
        // Вычисляем коэффициент масштабирования относительно базовой ширины 100
        double k = width / 100.0;
        // Масштабируем группу по оси X
        g.setScaleX(k);
        // Масштабируем группу по оси Y
        g.setScaleY(k);
        // Возвращаем готовый векторный силуэт
        return g;
    }
}
