package org.example.wearthercheckdemo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class WeatherSseService {

    @Value("${weatherapi.key}")
    private String apiKey;

    private final WebClient webClient;
    private final Map<String, List<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final Map<String, String> cacheWeatherData = new ConcurrentHashMap<>();
    private final ExecutorService executorService = Executors.newCachedThreadPool();

    public WeatherSseService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.baseUrl("https://api.weatherapi.com/v1").build();
    }
    public SseEmitter subscribe(String city) {
        SseEmitter emitter = new SseEmitter(1800000L);
        String cleanCity = city.trim();

        emitters.computeIfAbsent(cleanCity, k -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> removeEmitter(cleanCity, emitter));
        emitter.onTimeout(() -> removeEmitter(cleanCity, emitter));
        emitter.onError((e) -> removeEmitter(cleanCity, emitter));

        executorService.submit(() -> {
            try {
                String data = cacheWeatherData.containsKey(cleanCity)
                        ? cacheWeatherData.get(cleanCity)
                        : fetchWeatherData(cleanCity);

                if (data != null) {
                    cacheWeatherData.put(cleanCity, data);
                    emitter.send(SseEmitter.event().name("weather-update").data(data));
                }
            } catch (Exception e) {
                if (e.getClass().getName().contains("ClientAbortException") || (e.getMessage() != null && e.getMessage().contains("aborted"))) {
                    System.out.println("Client ngắt kết nối sớm lúc khởi tạo cho: " + cleanCity);
                } else {
                    System.err.println("Lỗi gửi dữ liệu ban đầu cho " + cleanCity + ": " + e.getMessage());
                }
            }
        });

        return emitter;
    }

    @Scheduled(fixedRate = 30000)
    public void broadcastWeatherUpdates() {
        emitters.forEach((city, cityEmitters) -> {
            if (!cityEmitters.isEmpty()) {
                executorService.submit(() -> {
                    try {
                        String weatherData = fetchWeatherData(city);
                        if (weatherData != null) {
                            cacheWeatherData.put(city, weatherData);
                            for (SseEmitter emitter : cityEmitters) {
                                try {
                                    emitter.send(SseEmitter.event().name("weather-update").data(weatherData));
                                } catch (IOException e) {
                                    emitter.completeWithError(e);
                                    removeEmitter(city, emitter);
                                }
                            }
                        }
                    } catch (Exception e) {
                        System.err.println("Lỗi cập nhật định kỳ cho thành phố " + city + ": " + e.getMessage());
                    }
                });
            }
        });
    }

    public String getWeatherRest(String locationQuery) {
        String cleanQuery = locationQuery.trim();
        if (cacheWeatherData.containsKey(cleanQuery)) {
            return cacheWeatherData.get(cleanQuery);
        }
        String data = fetchWeatherData(cleanQuery);
        if (data != null) {
            cacheWeatherData.put(cleanQuery, data);
        }
        return data;
    }

    private String fetchWeatherData(String city) {
        try {
            return this.webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/forecast.json")
                            .queryParam("key", apiKey)
                            .queryParam("q", city)
                            .queryParam("days", 3)
                            .queryParam("aqi", "no")
                            .queryParam("alerts", "no")
                            .queryParam("lang", "vi")
                            .build())
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
        } catch (Exception e) {
            System.err.println("Không thể kết nối tới WeatherAPI của thành phố: " + city);
            return null;
        }
    }

    private void removeEmitter(String city, SseEmitter emitter) {
        List<SseEmitter> cityEmitters = emitters.get(city);
        if (cityEmitters != null) {
            cityEmitters.remove(emitter);
            if (cityEmitters.isEmpty()) {
                emitters.remove(city);
                cacheWeatherData.remove(city);
            }
        }
    }
}