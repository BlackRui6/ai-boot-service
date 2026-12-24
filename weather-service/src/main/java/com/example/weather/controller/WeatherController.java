package com.example.weather.controller;

import com.example.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 天气查询接口
 * 占位数据：后续替换为真实天气服务商 API（和风天气/高德等）
 */
@RestController
@RequestMapping("/weather")
public class WeatherController {

    @GetMapping("/query")
    public Result<Map<String, Object>> query(@RequestParam(defaultValue = "北京") String city) {
        Map<String, Object> data = new HashMap<>();
        data.put("city", city);
        data.put("temperature", "23℃");
        data.put("weather", "晴");
        data.put("humidity", "45%");
        data.put("wind", "东风 2级");
        data.put("pm25", "35");
        data.put("airQuality", "优");
        data.put("feelTemp", "25℃");
        data.put("note", "占位数据，接入真实天气API后替换");

        // 未来 5 天预报
        List<Map<String, Object>> forecast = new ArrayList<>();
        String[] days = {"今天", "明天", "后天", "周四", "周五"};
        String[] weathers = {"晴", "多云", "小雨", "晴", "阴"};
        String[] highs = {"26", "25", "22", "27", "24"};
        String[] lows = {"15", "14", "13", "16", "15"};
        for (int i = 0; i < days.length; i++) {
            Map<String, Object> day = new HashMap<>();
            day.put("day", days[i]);
            day.put("weather", weathers[i]);
            day.put("high", highs[i] + "℃");
            day.put("low", lows[i] + "℃");
            forecast.add(day);
        }
        data.put("forecast", forecast);
        return Result.success(data);
    }
}
