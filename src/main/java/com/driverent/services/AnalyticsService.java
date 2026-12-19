// Указываем пакет сервисов бизнес-логики
package com.driverent.services;

// Импортируем класс конфигурации подключения к БД
import com.driverent.config.DatabaseConfig;
// Импортируем классы JDBC
import java.sql.*;
// Импортируем класс YearMonth для группировки доходов по месяцам
import java.time.YearMonth;
// Импортируем коллекции Java (List, ArrayList, Map, TreeMap)
import java.util.*;
// Импортируем коллекторы Stream API для группировки и суммирования
import java.util.stream.Collectors;

// =========================================================================
// Блок: Сервис аналитики выручки (AnalyticsService)
// =========================================================================
// Класс вычисляет суммарный доход по завершённым арендам в разрезе месяцев
public class AnalyticsService {

    // =========================================================================
    // Блок: Расчёт помесячной выручки по завершённым арендам
    // =========================================================================
    // Загружаем завершённые аренды из БД и группируем их суммы по месяцу возврата
    public Map<YearMonth, Double> calculateRevenueByMonth() {
        // Создаём временный список строк с датой окончания и стоимостью каждой аренды
        List<String[]> completed = new ArrayList<>();
        // Открываем соединение и выбираем все аренды со статусом COMPLETED
        try (Connection c = DatabaseConfig.connect();
             PreparedStatement p = c.prepareStatement("SELECT end_date,total_price FROM rentals WHERE status='COMPLETED' ORDER BY end_date");
             ResultSet r = p.executeQuery()) {
            // Сохраняем дату окончания и сумму каждой завершённой аренды в список
            while (r.next()) {
                completed.add(new String[] { r.getString("end_date"), Double.toString(r.getDouble("total_price")) });
            }
        } catch (SQLException e) {
            // При ошибке чтения из БД оборачиваем исключение в IllegalStateException
            throw new IllegalStateException("Could not load completed rental revenue.", e);
        }
        // Группируем записи по YearMonth даты возврата в отсортированную TreeMap и суммируем выручку
        return completed.stream().collect(
            Collectors.groupingBy(
                // Извлекаем год и месяц из даты окончания аренды
                row -> YearMonth.from(java.time.LocalDate.parse(row[0])),
                // Используем TreeMap для хронологической сортировки месяцев
                TreeMap::new,
                // Суммируем стоимость всех аренд внутри каждого месяца
                Collectors.summingDouble(row -> Double.parseDouble(row[1]))
            )
        );
    }
}
