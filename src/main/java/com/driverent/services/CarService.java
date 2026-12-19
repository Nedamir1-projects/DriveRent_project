// Указываем пакет сервисов бизнес-логики
package com.driverent.services;

// Импортируем модель автомобиля
import com.driverent.models.Car;
// Импортируем репозиторий автомобилей
import com.driverent.repositories.CarRepository;
// Импортируем менеджер сессии для определения роли пользователя
import com.driverent.SessionManager;
// Импортируем класс исключений SQL
import java.sql.SQLException;
// Импортируем коллекции Java
import java.util.*;

// =========================================================================
// Блок: Сервис работы с автомобилями (CarService)
// =========================================================================
// Класс инкапсулирует фильтрацию, поиск и получение доступных машин поверх CarRepository
public class CarService {

    // -------------------------------------------------------------------------
    // Блок: Поле репозитория и конструктор
    // -------------------------------------------------------------------------
    // Храним ссылку на репозиторий автомобилей
    private final CarRepository repo;

    // Принимаем репозиторий автомобилей через конструктор
    public CarService(CarRepository repo) {
        // Сохраняем переданный репозиторий в поле экземпляра
        this.repo = repo;
    }

    // =========================================================================
    // Блок: Фильтрация автомобилей по категории и диапазону цены
    // =========================================================================
    // Возвращаем автомобили, соответствующие выбранной категории и границам цены за день
    public List<Car> filterCars(String category, double minPrice, double maxPrice) throws SQLException {
        // Проверяем корректность границ цены (неотрицательный минимум, не NaN, max >= min)
        if (!Double.isFinite(minPrice) || minPrice < 0 || Double.isNaN(maxPrice) || maxPrice < minPrice) {
            throw new IllegalArgumentException("Price limits are invalid.");
        }
        // Нормализуем выбранную категорию (null, если категория не задана или пуста)
        String selected = category == null || category.isBlank() ? null : category.trim();
        // Загружаем все машины для администратора или только доступные для клиента
        List<Car> cars = SessionManager.hasRole("ADMIN") ? repo.all("") : repo.available();
        // Фильтруем поток автомобилей по категории и суточной стоимости и возвращаем список
        return cars.stream()
            // Оставляем машины с подходящей категорией (или все, если категория не выбрана)
            .filter(car -> selected == null || car.category().equalsIgnoreCase(selected))
            // Оставляем машины, чья цена за день попадает в диапазон [minPrice, maxPrice]
            .filter(car -> car.pricePerDay() >= minPrice && car.pricePerDay() <= maxPrice)
            // Собираем отфильтрованный результат в неизменяемый список
            .toList();
    }

    // =========================================================================
    // Блок: Поиск и список доступных автомобилей
    // =========================================================================
    // Выполняем поиск автомобилей по тексту через репозиторий
    public List<Car> search(String text) throws SQLException {
        // Передаём пустую строку вместо null, чтобы SQL-поиск работал безопасно
        return repo.all(text == null ? "" : text);
    }

    // Возвращаем список всех доступных для аренды автомобилей
    public List<Car> available() throws SQLException {
        // Делегируем получение доступных машин репозиторию
        return repo.available();
    }
}
