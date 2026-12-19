// Указываем пакет конфигурации базы данных
package com.driverent.config;

// Импортируем классы JDBC для работы с SQL-базой данных
import java.sql.*;
// Импортируем классы NIO для работы с путями файловой системы
import java.nio.file.*;

// =========================================================================
// Блок: Конфигурация и инициализация базы данных SQLite
// =========================================================================
// Объявляем финальный класс для подключения и настройки базы данных
public final class DatabaseConfig {

    // -------------------------------------------------------------------------
    // Блок: Настройки подключения и конструктор
    // -------------------------------------------------------------------------
    // Задаём JDBC-адрес локального файла базы данных SQLite
    private static final String URL = "jdbc:sqlite:driverent.db";

    // Делаем конструктор приватным, чтобы нельзя было создать объект класса
    private DatabaseConfig() {
    }

    // =========================================================================
    // Блок: Установка соединения с базой данных
    // =========================================================================
    // Открываем новое соединение с SQLite и включаем проверку внешних ключей
    public static Connection connect() throws SQLException {
        // Создаём подключение к базе данных по заданному URL
        Connection c = DriverManager.getConnection(URL);
        // Открываем SQL-оператор с автоматическим закрытием после использования
        try (Statement s = c.createStatement()) {
            // Включаем поддержку ограничений внешних ключей (FOREIGN KEY) в SQLite
            s.execute("PRAGMA foreign_keys = ON");
        }
        // Возвращаем готовое подключение вызывающему коду
        return c;
    }

    // =========================================================================
    // Блок: Создание таблиц и индексов базы данных
    // =========================================================================
    // Создаём структуру таблиц при первом запуске и заполняем начальными данными
    public static void initialize() throws SQLException {
        // Открываем соединение и SQL-оператор в блоке try-with-resources
        try (Connection c = connect(); Statement s = c.createStatement()) {
            // Создаём таблицу пользователей, если она ещё не существует
            s.executeUpdate("CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE NOT NULL, email TEXT UNIQUE NOT NULL, password_hash TEXT NOT NULL, password_salt TEXT NOT NULL, role TEXT NOT NULL CHECK(role IN ('ADMIN','USER')), created_at TEXT NOT NULL)");
            // Создаём таблицу автомобилей, если она ещё не существует
            s.executeUpdate("CREATE TABLE IF NOT EXISTS cars(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, brand TEXT NOT NULL, model TEXT NOT NULL, category TEXT NOT NULL, year INTEGER, price_per_day REAL NOT NULL, description TEXT, image_path TEXT, status TEXT NOT NULL)");
            // Создаём таблицу аренд со ссылками на пользователей и автомобили
            s.executeUpdate("CREATE TABLE IF NOT EXISTS rentals(id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL REFERENCES users(id), car_id INTEGER NOT NULL REFERENCES cars(id), start_date TEXT NOT NULL, end_date TEXT NOT NULL, total_price REAL NOT NULL, status TEXT NOT NULL, created_at TEXT NOT NULL)");
            // Создаём индекс по автомобилю и датам аренды для быстрого поиска пересечений
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_rentals_car_dates ON rentals(car_id,start_date,end_date)");
        }
        // Вызываем наполнение базы начальными тестовыми данными
        seed();
    }

    // =========================================================================
    // Блок: Первичное заполнение базы данных (seed)
    // =========================================================================
    // Добавляем стартовые автомобили и администратора, если их ещё нет в базе
    private static void seed() throws SQLException {
        // ---------------------------------------------------------------------
        // Подраздел: Стартовый список автомобилей
        // ---------------------------------------------------------------------
        // Проверяем, сколько записей сейчас находится в таблице cars
        try (Connection c = connect();
             PreparedStatement p = c.prepareStatement("SELECT COUNT(*) FROM cars");
             ResultSet r = p.executeQuery()) {
            // Если таблица автомобилей пуста, добавляем базовый автопарк
            if (r.next() && r.getInt(1) == 0) {
                // Подготавливаем SQL-запрос для пакетной вставки автомобилей
                try (PreparedStatement add = c.prepareStatement("INSERT INTO cars(name,brand,model,category,year,price_per_day,description,image_path,status) VALUES(?,?,?,?,?,?,?,?,?)")) {
                    // Описываем массив начальных автомобилей для автопарка
                    Object[][] rows = {
                        // Запись для Mercedes-Benz E-Class
                        {"Mercedes-Benz E-Class", "Mercedes-Benz", "E-Class", "Luxury", 2023, 145.0, "Elegant executive comfort for every journey.", "", "AVAILABLE"},
                        // Запись для BMW X5
                        {"BMW X5", "BMW", "X5", "SUV", 2024, 180.0, "Confident performance with room for the whole crew.", "", "AVAILABLE"},
                        // Запись для Audi A5 Cabriolet
                        {"Audi A5 Cabriolet", "Audi", "A5 Cabriolet", "Convertible", 2022, 155.0, "Open-air driving with refined German engineering.", "", "AVAILABLE"},
                        // Запись для Toyota Camry
                        {"Toyota Camry", "Toyota", "Camry", "Sedan", 2023, 68.0, "A smooth, dependable choice for city and highway.", "", "AVAILABLE"}
                    };
                    // Проходим по каждой строке стартовых данных автомобиля
                    for (Object[] row : rows) {
                        // Заполняем все параметры SQL-запроса значениями из текущей строки
                        for (int i = 0; i < row.length; i++) {
                            // Устанавливаем i-й параметр (нумерация в JDBC начинается с 1)
                            add.setObject(i + 1, row[i]);
                        }
                        // Добавляем подготовленную запись в пакет для вставки
                        add.addBatch();
                    }
                    // Выполняем пакетную вставку всех автомобилей одним запросом
                    add.executeBatch();
                }
            }
        }

        // ---------------------------------------------------------------------
        // Подраздел: Создание учётной записи администратора по умолчанию
        // ---------------------------------------------------------------------
        // Проверяем наличие хотя бы одного администратора в таблице users
        try (Connection c = connect();
             PreparedStatement p = c.prepareStatement("SELECT COUNT(*) FROM users WHERE role='ADMIN'");
             ResultSet r = p.executeQuery()) {
            // Если администратора ещё нет, создаём его с временным паролем
            if (r.next() && r.getInt(1) == 0) {
                // Хешируем временный пароль администратора вместе со случайной солью
                byte[][] h = com.driverent.utils.PasswordUtil.hash("ChangeMe123!".toCharArray());
                // Подготавливаем SQL-запрос для добавления учётной записи администратора
                try (PreparedStatement a = c.prepareStatement("INSERT INTO users(username,email,password_hash,password_salt,role,created_at) VALUES(?,?,?,?,?,?)")) {
                    // Указываем имя пользователя admin
                    a.setString(1, "admin");
                    // Указываем почту администратора по умолчанию
                    a.setString(2, "admin@driverent.local");
                    // Кодируем хеш пароля в Base64 и записываем в 3-й параметр
                    a.setString(3, java.util.Base64.getEncoder().encodeToString(h[0]));
                    // Кодируем соль пароля в Base64 и записываем в 4-й параметр
                    a.setString(4, java.util.Base64.getEncoder().encodeToString(h[1]));
                    // Назначаем роль ADMIN
                    a.setString(5, "ADMIN");
                    // Записываем текущую дату и время создания учётной записи
                    a.setString(6, java.time.LocalDateTime.now().toString());
                    // Выполняем вставку администратора в базу данных
                    a.executeUpdate();
                }
            }
        }
    }
}
