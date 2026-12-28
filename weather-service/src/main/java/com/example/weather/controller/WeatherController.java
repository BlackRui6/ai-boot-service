package com.example.weather.controller;

import com.example.common.Result;
import com.example.weather.WeatherService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 天气查询接口（调用 Open-Meteo 实时接口）
 *   GET /weather/query?city=北京          按城市名查询
 *   GET /weather/query?lat=39.9&lon=116.4 按经纬度查询（定位）
 *   GET /weather/search?keyword=上海       城市搜索建议（添加城市用）
 */
@RestController
@RequestMapping("/weather")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping("/query")
    public Result<Map<String, Object>> query(@RequestParam(required = false) String city,
                                             @RequestParam(required = false) Double lat,
                                             @RequestParam(required = false) Double lon) {
        try {
            if (lat != null && lon != null) {
                Map<String, Object> data = weatherService.queryByLocation(lat, lon);
                data.put("city", "当前位置");
                return Result.success(data);
            }
            String c = (city == null || city.trim().isEmpty()) ? "北京" : city.trim();
            return Result.success(weatherService.queryByCity(c));
        } catch (Exception e) {
            return Result.error("天气查询失败：" + e.getMessage());
        }
    }

    @GetMapping("/search")
    public Result<List<Map<String, Object>>> search(@RequestParam String keyword) {
        try {
            return Result.success(weatherService.searchCities(keyword));
        } catch (Exception e) {
            return Result.error("城市搜索失败：" + e.getMessage());
        }
    }
}
