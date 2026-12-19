// Указываем пакет репозиториев доступа к базе данных
package com.driverent.repositories;

// Импортируем класс конфигурации подключения к базе данных
import com.driverent.config.DatabaseConfig;
// Импортируем модель автомобиля
import com.driverent.models.Car;
// Импортируем менеджер сессии для проверки прав администратора
import com.driverent.SessionManager;
// Импортируем классы JDBC для работы с SQL-запросами
import java.sql.*;
// Импортируем коллекции Java (List, ArrayList, Set)
import java.util.*;

// =========================================================================
// Блок: Репозиторий автомобилей (CarRepository)
// =========================================================================
// Класс отвечает за чтение, сохранение, удаление и обновление статусов машин в SQLite
public class CarRepository {

    // =========================================================================
    // Блок: Преобразование строки ResultSet в объект Car
    // =========================================================================
    // Считываем поля одной строки результата SQL-запроса и создаём запись Car
    private Car read(ResultSet r) throws SQLException {
        // Возвращаем новый объект Car, заполненный значениями соответствующих колонок
        return new Car(
            // Идентификатор автомобиля
            r.getInt("id"),
            // Полное название автомобиля
            r.getString("name"),
            // Марка автомобиля
            r.getString("brand"),
            // Модель автомобиля
            r.getString("model"),
            // Категория автомобиля
            r.getString("category"),
            // Год выпуска автомобиля
            r.getInt("year"),
            // Цена аренды за день
            r.getDouble("price_per_day"),
            // Описание автомобиля
            r.getString("description"),
            // Путь к фотографии автомобиля
            r.getString("image_path"),
            // Текущий статус автомобиля
            r.getString("status")
        );
    }

    // =========================================================================
    // Блок: Поиск и получение списков автомобилей
    // =========================================================================
    // Возвращаем все автомобили, подходящие под строку поиска (только для администратора)
    public List<Car> all(String search) throws SQLException {
        // Проверяем, что текущий пользователь имеет права администратора
        requireAdmin();
        // Создаём результирующий список автомобилей
        List<Car> a = new ArrayList<>();
        // Открываем соединение и подготавливаем параметризованный SQL-запрос поиска
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement p = c.prepareStatement("SELECT * FROM cars WHERE name LIKE ? OR brand LIKE ? OR category LIKE ? ORDER BY brand,model")) {
            // Заполняем все три параметра LIKE шаблоном поиска
            for (int i = 1; i <= 3; i++) {
                // Подставляем шаблон "%search%" в i-й параметр запроса
                p.setString(i, "%" + search + "%");
            }
            // Выполняем запрос и считываем все найденные строки
            try (ResultSet r = p.executeQuery()) {
                // Проходим по каждой строке результата и добавляем Car в список
                while (r.next()) {
                    a.add(read(r));
                }
            }
        }
        // Возвращаем собранный список автомобилей
        return a;
    }

    // Возвращаем список всех автомобилей со статусом AVAILABLE
    public List<Car> available() throws SQLException {
        // Создаём список для доступных автомобилей
        List<Car> a = new ArrayList<>();
        // Открываем соединение, подготавливаем и сразу выполняем запрос
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement p = c.prepareStatement("SELECT * FROM cars WHERE status='AVAILABLE' ORDER BY brand,model");
             ResultSet r = p.executeQuery()) {
            // Считываем все строки результата в список
            while (r.next()) {
                a.add(read(r));
            }
        }
        // Возвращаем список доступных машин
        return a;
    }

    // =========================================================================
    // Блок: Добавление и обновление автомобиля
    // =========================================================================
    // Сохраняем новый автомобиль (id == 0) или обновляем существующий (только для администратора)
    public void save(Car x) throws SQLException {
        // Проверяем наличие прав администратора
        requireAdmin();
        // Валидируем обязательные поля, год выпуска, цену и допустимость статуса
        if (x == null
            || x.brand() == null || x.brand().isBlank()
            || x.model() == null || x.model().isBlank()
            || x.category() == null || x.category().isBlank()
            || x.year() < 1900 || x.year() > 2100
            || !Double.isFinite(x.pricePerDay()) || x.pricePerDay() <= 0
            || x.status() == null || !Set.of("AVAILABLE", "RENTED", "MAINTENANCE").contains(x.status())) {
            // При невалидных данных выбрасываем исключение с описанием ошибки
            throw new SQLException("Car details are invalid.");
        }
        // Выбираем SQL-запрос INSERT для новой машины или UPDATE для существующей
        String q = x.id() == 0
            ? "INSERT INTO cars(name,brand,model,category,year,price_per_day,description,image_path,status) VALUES(?,?,?,?,?,?,?,?,?)"
            : "UPDATE cars SET name=?,brand=?,model=?,category=?,year=?,price_per_day=?,description=?,image_path=?,status=? WHERE id=?";
        // Открываем соединение и подготавливаем выбранный запрос
        try (Connection c = DatabaseConfig.connect(); PreparedStatement p = c.prepareStatement(q)) {
            // Заводим счётчик индекса параметра JDBC (начинается с 1)
            int i = 1;
            // Задаём полное название автомобиля
            p.setString(i++, x.name());
            // Задаём марку автомобиля
            p.setString(i++, x.brand());
            // Задаём модель автомобиля
            p.setString(i++, x.model());
            // Задаём категорию автомобиля
            p.setString(i++, x.category());
            // Задаём год выпуска
            p.setInt(i++, x.year());
            // Задаём дневную стоимость аренды
            p.setDouble(i++, x.pricePerDay());
            // Задаём описание автомобиля
            p.setString(i++, x.description());
            // Задаём путь к изображению
            p.setString(i++, x.imagePath());
            // Задаём статус автомобиля
            p.setString(i++, x.status());
            // Если обновляем существующую запись, указываем её id в условии WHERE
            if (x.id() != 0) {
                p.setInt(i, x.id());
            }
            // Выполняем вставку или обновление записи в базе данных
            p.executeUpdate();
        }
    }

    // =========================================================================
    // Блок: Удаление автомобиля и изменение его статуса
    // =========================================================================
    // Удаляем автомобиль по id, если по нему нет активных, ожидающих или приостановленных аренд
    public void delete(int id) throws SQLException {
        // Проверяем права администратора
        requireAdmin();
        // Сначала проверяем, есть ли связанные незавершённые аренды у этого автомобиля
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement check = c.prepareStatement("SELECT COUNT(*) FROM rentals WHERE car_id=? AND status IN ('ACTIVE','PAUSED','PENDING')")) {
            // Передаём идентификатор автомобиля в запрос проверки
            check.setInt(1, id);
            // Выполняем запрос подсчёта связанных аренд
            try (ResultSet r = check.executeQuery()) {
                // Если найдена хотя бы одна активная/ожидающая/приостановленная аренда, запрещаем удаление
                if (r.next() && r.getInt(1) > 0) {
                    throw new SQLException("This car has pending, active or paused rentals and cannot be deleted.");
                }
            }
        }
        // Если препятствий нет, удаляем запись автомобиля из таблицы cars
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement p = c.prepareStatement("DELETE FROM cars WHERE id=?")) {
            // Передаём идентификатор удаляемого автомобиля
            p.setInt(1, id);
            // Выполняем удаление записи
            p.executeUpdate();
        }
    }

    // Обновляем статус доступности автомобиля по его идентификатору
    public void setStatus(int id, String status) throws SQLException {
        // Проверяем права администратора
        requireAdmin();
        // Убеждаемся, что переданный статус входит в разрешённый список
        if (status == null || !Set.of("AVAILABLE", "RENTED", "MAINTENANCE").contains(status)) {
            throw new SQLException("Unsupported car status.");
        }
        // Открываем соединение и обновляем поле status для указанного автомобиля
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement p = c.prepareStatement("UPDATE cars SET status=? WHERE id=?")) {
            // Задаём новый статус автомобиля
            p.setString(1, status);
            // Задаём идентификатор автомобиля
            p.setInt(2, id);
            // Выполняем SQL-обновление
            p.executeUpdate();
        }
    }

    // =========================================================================
    // Блок: Проверка прав администратора
    // =========================================================================
    // Выбрасываем исключение, если текущий пользователь не является администратором
    private void requireAdmin() throws SQLException {
        // Проверяем роль ADMIN в текущей сессии
        if (!SessionManager.hasRole("ADMIN")) {
            throw new SQLException("Administrator access is required.");
        }
    }
}
