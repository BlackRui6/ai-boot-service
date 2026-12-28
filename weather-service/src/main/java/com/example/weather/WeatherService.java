package com.example.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 天气服务：调用 Open-Meteo 免费开放接口（无需 API Key）
 *   地理编码（城市 → 经纬度）：https://geocoding-api.open-meteo.com/v1/search
 *   实时天气 + 未来 5 天预报：https://api.open-meteo.com/v1/forecast
 */
@Service
public class WeatherService {

    private static final String GEO_URL = "https://geocoding-api.open-meteo.com/v1/search";
    private static final String FORECAST_URL = "https://api.open-meteo.com/v1/forecast";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 按城市名查询天气
     */
    public Map<String, Object> queryByCity(String city) throws Exception {
        if (city == null || city.trim().isEmpty()) {
            throw new IllegalArgumentException("城市不能为空");
        }
        Map<String, Object> geo = geocode(city.trim());
        double lat = ((Number) geo.get("latitude")).doubleValue();
        double lon = ((Number) geo.get("longitude")).doubleValue();
        Map<String, Object> data = queryByLocation(lat, lon);
        data.put("city", geo.get("name"));
        data.put("province", geo.get("admin1"));
        data.put("country", geo.get("country"));
        return data;
    }

    /**
     * 按经纬度查询天气（定位）
     */
    public Map<String, Object> queryByLocation(double lat, double lon) throws Exception {
        String url = FORECAST_URL
                + "?latitude=" + lat
                + "&longitude=" + lon
                + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,wind_direction_10m"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min"
                + "&forecast_days=5&timezone=auto";
        JsonNode root = getJson(url);

        JsonNode current = root.path("current");
        JsonNode daily = root.path("daily");

        Map<String, Object> data = new LinkedHashMap<>();
        double temp = current.path("temperature_2m").asDouble();
        int weatherCode = current.path("weather_code").asInt();
        data.put("temperature", Math.round(temp) + "℃");
        data.put("temperatureValue", temp);
        data.put("weather", weatherText(weatherCode));
        data.put("weatherCode", weatherCode);
        data.put("humidity", current.path("relative_humidity_2m").asInt() + "%");
        data.put("feelTemp", Math.round(current.path("apparent_temperature").asDouble()) + "℃");
        data.put("wind", windText(current.path("wind_speed_10m").asDouble(), current.path("wind_direction_10m").asInt()));
        data.put("latitude", lat);
        data.put("longitude", lon);

        // 未来 5 天预报
        List<Map<String, Object>> forecast = new ArrayList<>();
        JsonNode dates = daily.path("time");
        JsonNode codes = daily.path("weather_code");
        JsonNode highs = daily.path("temperature_2m_max");
        JsonNode lows = daily.path("temperature_2m_min");
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        LocalDate today = LocalDate.now();
        String[] dayNames = {"今天", "明天", "后天"};
        for (int i = 0; i < dates.size(); i++) {
            Map<String, Object> day = new LinkedHashMap<>();
            String dateStr = dates.get(i).asText();
            String label;
            if (i < dayNames.length) {
                label = dayNames[i];
            } else {
                LocalDate d = LocalDate.parse(dateStr, df);
                label = "周" + "日一二三四五六".charAt(d.getDayOfWeek().getValue() % 7);
            }
            day.put("day", label);
            day.put("date", dateStr);
            day.put("weather", weatherText(codes.get(i).asInt()));
            day.put("weatherCode", codes.get(i).asInt());
            day.put("high", Math.round(highs.get(i).asDouble()) + "℃");
            day.put("low", Math.round(lows.get(i).asDouble()) + "℃");
            forecast.add(day);
        }
        data.put("forecast", forecast);
        return data;
    }

    /**
     * 城市地理编码（城市名 → 经纬度 + 行政区信息）
     */
    public Map<String, Object> geocode(String city) throws Exception {
        String url = GEO_URL + "?name=" + URLEncoder.encode(city, "UTF-8") + "&count=1&language=zh&format=json";
        JsonNode root = getJson(url);
        JsonNode results = root.path("results");
        if (results == null || results.size() == 0) {
            throw new IllegalArgumentException("未找到城市：" + city);
        }
        JsonNode r = results.get(0);
        Map<String, Object> geo = new LinkedHashMap<>();
        geo.put("name", r.path("name").asText());
        geo.put("latitude", r.path("latitude").asDouble());
        geo.put("longitude", r.path("longitude").asDouble());
        geo.put("admin1", r.path("admin1").asText(""));
        geo.put("country", r.path("country").asText(""));
        return geo;
    }

    /**
     * 城市搜索建议：返回前 N 个匹配城市（用于前端"添加城市"搜索）
     */
    public List<Map<String, Object>> searchCities(String keyword) throws Exception {
        List<Map<String, Object>> list = new ArrayList<>();
        if (keyword == null || keyword.trim().isEmpty()) {
            return list;
        }
        String url = GEO_URL + "?name=" + URLEncoder.encode(keyword.trim(), "UTF-8") + "&count=8&language=zh&format=json";
        JsonNode root = getJson(url);
        JsonNode results = root.path("results");
        if (results != null) {
            for (JsonNode r : results) {
                Map<String, Object> geo = new LinkedHashMap<>();
                geo.put("name", r.path("name").asText());
                geo.put("latitude", r.path("latitude").asDouble());
                geo.put("longitude", r.path("longitude").asDouble());
                geo.put("admin1", r.path("admin1").asText(""));
                geo.put("country", r.path("country").asText(""));
                list.add(geo);
            }
        }
        return list;
    }

    /**
     * Let's Encrypt ISRG Root X1 根证书（JDK 8 自带 cacerts 缺失，仅补充该可信根证书，保留完整证书链校验）
     */
    private static final String ISRG_ROOT_X1 =
            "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"
          + "m+kXQ99b21/+jh5Xos1AnX5iItreGCc=";

    /**
     * 构建 SSLContext：以 JVM 默认信任库为基础，额外加入 ISRG Root X1 根证书后，
     * 使用标准 TrustManagerFactory 执行完整的证书链与签名校验（不关闭校验）
     */
    private static javax.net.ssl.SSLContext buildSslContext() {
        try {
            java.security.KeyStore ks = java.security.KeyStore.getInstance("JKS");
            ks.load(null, null);
            // 1) 复制 JVM 默认信任库中的全部证书
            javax.net.ssl.TrustManagerFactory def = javax.net.ssl.TrustManagerFactory.getInstance(
                    javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
            def.init((java.security.KeyStore) null);
            int i = 0;
            for (javax.net.ssl.TrustManager tm : def.getTrustManagers()) {
                if (tm instanceof javax.net.ssl.X509TrustManager) {
                    for (java.security.cert.X509Certificate c : ((javax.net.ssl.X509TrustManager) tm).getAcceptedIssuers()) {
                        ks.setCertificateEntry("default-" + (i++), c);
                    }
                    break;
                }
            }
            // 2) 追加 ISRG Root X1 根证书
            java.security.cert.X509Certificate isrg = parseCertificate(ISRG_ROOT_X1);
            if (isrg != null) {
                ks.setCertificateEntry("isrg-root-x1", isrg);
            }
            javax.net.ssl.TrustManagerFactory tmf = javax.net.ssl.TrustManagerFactory.getInstance(
                    javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            javax.net.ssl.SSLContext ctx = javax.net.ssl.SSLContext.getInstance("TLS");
            ctx.init(null, tmf.getTrustManagers(), new java.security.SecureRandom());
            return ctx;
        } catch (Exception e) {
            return null;
        }
    }

    private static java.security.cert.X509Certificate parseCertificate(String base64) {
        try {
            byte[] der = java.util.Base64.getDecoder().decode(base64.replaceAll("\\s", ""));
            java.io.ByteArrayInputStream in = new java.io.ByteArrayInputStream(der);
            java.security.cert.CertificateFactory cf = java.security.cert.CertificateFactory.getInstance("X.509");
            return (java.security.cert.X509Certificate) cf.generateCertificate(in);
        } catch (Exception e) {
            return null;
        }
    }

    private JsonNode getJson(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        if (conn instanceof javax.net.ssl.HttpsURLConnection) {
            javax.net.ssl.SSLContext ctx = buildSslContext();
            if (ctx != null) {
                ((javax.net.ssl.HttpsURLConnection) conn).setSSLSocketFactory(ctx.getSocketFactory());
            }
        }
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("Accept", "application/json");
        try (InputStream is = conn.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return MAPPER.readTree(sb.toString());
        } finally {
            conn.disconnect();
        }
    }

    /**
     * WMO 天气代码 → 中文描述
     */
    private String weatherText(int code) {
        if (code == 0) return "晴";
        if (code == 1) return "晴间多云";
        if (code == 2) return "多云";
        if (code == 3) return "阴";
        if (code == 45 || code == 48) return "雾";
        if (code >= 51 && code <= 57) return "毛毛雨";
        if (code >= 61 && code <= 67) return "雨";
        if (code >= 71 && code <= 77) return "雪";
        if (code >= 80 && code <= 82) return "阵雨";
        if (code == 85 || code == 86) return "阵雪";
        if (code >= 95) return "雷阵雨";
        return "多云";
    }

    private String windText(double speedKmh, int directionDeg) {
        String dir = windDirection(directionDeg);
        // 蒲福风力等级（简化）：km/h → 级
        int level;
        if (speedKmh < 1) level = 0;
        else if (speedKmh < 6) level = 1;
        else if (speedKmh < 12) level = 2;
        else if (speedKmh < 20) level = 3;
        else if (speedKmh < 29) level = 4;
        else if (speedKmh < 39) level = 5;
        else if (speedKmh < 50) level = 6;
        else if (speedKmh < 62) level = 7;
        else level = 8;
        return dir + " " + level + "级";
    }

    private String windDirection(int deg) {
        if (deg >= 337 || deg < 23) return "北风";
        if (deg < 67) return "东北风";
        if (deg < 112) return "东风";
        if (deg < 157) return "东南风";
        if (deg < 202) return "南风";
        if (deg < 247) return "西南风";
        if (deg < 292) return "西风";
        return "西北风";
    }
}
