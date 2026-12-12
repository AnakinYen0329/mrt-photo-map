package com.yensf.mrtmap.controller;

import com.yensf.mrtmap.model.Station;
import com.yensf.mrtmap.service.StationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/stations")
public class StationController {

    private final StationService service;

    public StationController(StationService service) {
        this.service = service;
    }

    @GetMapping
    public List<Station> listStations() {
        return service.listStations();
    }

    @GetMapping("/{id}")
    public Station getStation(@PathVariable long id) {
        return service.getStation(id);
    }
}
