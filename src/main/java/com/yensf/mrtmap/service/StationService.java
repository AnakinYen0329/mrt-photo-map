package com.yensf.mrtmap.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.cache.CacheService;
import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.repository.StationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * 車站查詢。全部車站清單會快取在 Redis（stations:all，TTL 300 秒），
 * Redis 連不上時直接查資料庫；車站資料不會變動，所以快取不會有舊資料問題。
 */
@Service
public class StationService {

    private static final String ALL_STATIONS_KEY = "stations:all";

    private final StationRepository repository;
    private final CacheService cache;
    private final ObjectMapper objectMapper;

    public StationService(StationRepository repository, CacheService cache, ObjectMapper objectMapper) {
        this.repository = repository;
        this.cache = cache;
        this.objectMapper = objectMapper;
    }

    public List<Station> listStations() {
        String cached = cache.get(ALL_STATIONS_KEY);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, new TypeReference<List<Station>>() {
                });
            } catch (Exception ignored) {
                // 快取內容壞了就當作沒命中，繼續查資料庫。
            }
        }
        List<Station> stations = repository.findAll();
        try {
            cache.put(ALL_STATIONS_KEY, objectMapper.writeValueAsString(stations));
        } catch (Exception ignored) {
        }
        return stations;
    }

    public Station getStation(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Station not found: " + id));
    }
}
