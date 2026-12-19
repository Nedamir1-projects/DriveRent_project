// Указываем пакет контроллеров JavaFX
package com.driverent.controllers;

// Импортируем модель автомобиля
import com.driverent.models.Car;
// Импортируем репозиторий автомобилей для сохранения данных в БД
import com.driverent.repositories.CarRepository;
// Импортируем аннотацию @FXML
import javafx.fxml.FXML;
// Импортируем элементы управления JavaFX (TextField, TextArea, Label и др.)
import javafx.scene.control.*;
// Импортируем классы окон и диалога выбора файла (Stage, FileChooser)
import javafx.stage.*;
// Импортируем класс File для работы с выбранным файлом фотографии
import java.io.File;

// =========================================================================
// Блок: Контроллер формы добавления и редактирования автомобиля (CarFormController)
// =========================================================================
// Управляет заполнением полей, выбором фотографии и сохранением автомобиля
public class CarFormController {

    // =========================================================================
    // Блок: Параметры вызова формы и FXML-поля
    // =========================================================================
    // Храним редактируемый автомобиль (или null при добавлении нового)
    static Car editing;
    // Храним обратный вызов для обновления списка автомобилей после сохранения
    static Runnable refresh;

    // Привязываем текстовые поля марки, модели, категории, года, цены и пути к фото
    @FXML
    private TextField brand, model, category, year, price, imagePath;

    // Привязываем многострочное поле описания автомобиля
    @FXML
    private TextArea description;

    // Привязываем метку для отображения сообщений об ошибках валидации и сохранения
    @FXML
    private Label message;

    // =========================================================================
    // Блок: Инициализация формы (подстановка данных при редактировании)
    // =========================================================================
    // Заполняем поля формы значениями редактируемого автомобиля, если он передан
    @FXML
    private void initialize() {
        // Берём текущий редактируемый автомобиль
        Car c = editing;
        // Если мы в режиме редактирования, заполняем все поля его текущими значениями
        if (c != null) {
            // Заполняем марку автомобиля
            brand.setText(c.brand());
            // Заполняем модель автомобиля
            model.setText(c.model());
            // Заполняем категорию автомобиля
            category.setText(c.category());
            // Заполняем год выпуска
            year.setText(String.valueOf(c.year()));
            // Заполняем суточную стоимость аренды
            price.setText(String.valueOf(c.pricePerDay()));
            // Заполняем путь или URL фотографии
            imagePath.setText(c.imagePath());
            // Заполняем описание автомобиля
            description.setText(c.description());
        }
    }

    // =========================================================================
    // Блок: Выбор и копирование фотографии автомобиля
    // =========================================================================
    // Открываем файловый диалог и копируем выбранную картинку в локальную папку проекта
    @FXML
    private void chooseImage() {
        // Создаём стандартный системный диалог выбора файла
        FileChooser chooser = new FileChooser();
        // Задаём заголовок окна выбора файла
        chooser.setTitle("Choose car photograph");
        // Добавляем фильтр, разрешающий только файлы изображений
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Image files", "*.png", "*.jpg", "*.jpeg", "*.webp"));
        // Показываем диалог относительно текущего окна формы и получаем выбранный файл
        File f = chooser.showOpenDialog(brand.getScene().getWindow());
        // Если пользователь выбрал файл, копируем его в директорию resources/images/cars
        if (f != null) {
            try {
                // Определяем целевой каталог для хранения фотографий автомобилей
                java.nio.file.Path dir = java.nio.file.Path.of("resources", "images", "cars");
                // Создаём недостающие директории на диске
                java.nio.file.Files.createDirectories(dir);
                // Извлекаем расширение файла или используем ".jpg" по умолчанию
                String ext = f.getName().contains(".") ? f.getName().substring(f.getName().lastIndexOf('.')) : ".jpg";
                // Генерируем уникальное имя файла на основе UUID, чтобы избежать конфликтов
                java.nio.file.Path dest = dir.resolve(java.util.UUID.randomUUID() + ext);
                // Копируем выбранный файл в целевой каталог
                java.nio.file.Files.copy(f.toPath(), dest);
                // Записываем абсолютный путь к скопированному изображению в текстовое поле
                imagePath.setText(dest.toAbsolutePath().toString());
            } catch (Exception e) {
                // При ошибке копирования показываем текст ошибки в форме
                message.setText("Could not copy the photograph: " + e.getMessage());
            }
        }
    }

    // =========================================================================
    // Блок: Валидация и сохранение автомобиля
    // =========================================================================
    // Проверяем введённые значения, сохраняем автомобиль в БД и закрываем окно формы
    @FXML
    private void save() {
        // Пытаемся провалидировать поля и сохранить автомобиль
        try {
            // Проверяем, что марка, модель и категория не пусты
            if (brand.getText().isBlank() || model.getText().isBlank() || category.getText().isBlank()) {
                throw new IllegalArgumentException("Brand, model and category are required.");
            }
            // Преобразуем текст года выпуска в целое число
            int y = Integer.parseInt(year.getText());
            // Преобразуем текст суточной цены в вещественное число
            double p = Double.parseDouble(price.getText());
            // Проверяем допустимый диапазон года и положительную стоимость аренды
            if (y < 1900 || y > 2100 || p <= 0) {
                throw new IllegalArgumentException("Enter a valid year and a price above zero.");
            }
            // Убираем крайние пробелы у марки и модели
            String b = brand.getText().trim(), m = model.getText().trim();
            // Создаём объект Car (для нового авто id = 0 и статус AVAILABLE, для правки сохраняем старые)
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
            // Сохраняем автомобиль через репозиторий
            new CarRepository().save(car);
            // Если задан колбэк обновления списка, вызываем его
            if (refresh != null) {
                refresh.run();
            }
            // Сбрасываем ссылку на редактируемый автомобиль
            editing = null;
            // Закрываем модальное окно формы
            ((Stage) brand.getScene().getWindow()).close();
        } catch (Exception e) {
            // Отображаем сообщение об ошибке в метке message
            message.setText(e.getMessage() == null ? "Could not save car." : e.getMessage());
        }
    }

    // =========================================================================
    // Блок: Отмена редактирования и закрытие окна
    // =========================================================================
    // Обработчик кнопки Cancel: сбрасываем состояние и закрываем окно без сохранения
    @FXML
    private void cancel() {
        // Очищаем статическую ссылку на редактируемый автомобиль
        editing = null;
        // Закрываем текущее окно формы
        ((Stage) brand.getScene().getWindow()).close();
    }
}
