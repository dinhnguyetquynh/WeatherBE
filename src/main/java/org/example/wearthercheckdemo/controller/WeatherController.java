package org.example.wearthercheckdemo.controller;

import org.example.wearthercheckdemo.service.WeatherSseService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@CrossOrigin(origins = "*")
public class WeatherController {

    private final WeatherSseService weatherSseService;

    public WeatherController(WeatherSseService weatherSseService) {
        this.weatherSseService = weatherSseService;
    }

    @GetMapping(value = "/api/weather-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter getWeatherStream(@RequestParam String q) {
        System.out.println("Bắt đầu mở đường truyền SSE thời tiết cho: " + q);
        return weatherSseService.subscribe(q);
    }

    @GetMapping("/api/weather")
    public ResponseEntity<String> getWeather(@RequestParam String q) {
        String data = weatherSseService.getWeatherRest(q);
        if (data != null) {
            return ResponseEntity.ok(data);
        }
        return ResponseEntity.badRequest().body("{\"error\": \"Không thể lấy dữ liệu\"}");
    }
}