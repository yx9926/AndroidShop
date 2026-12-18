package com.example.mall.controller;

import com.example.mall.common.Result;
import com.example.mall.dto.CarouselForm;
import com.example.mall.dto.CarouselView;
import com.example.mall.service.CarouselService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CarouselController {
    private final CarouselService service;

    public CarouselController(CarouselService service) {
        this.service = service;
    }

    @ModelAttribute
    void preventStaleSchedules(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
    }

    @GetMapping("/home/carousel")
    public Result<CarouselView.Display> display() {
        return Result.ok(service.display());
    }

    @GetMapping("/admin/home/carousel")
    public Result<CarouselView> admin() {
        return Result.ok(service.view());
    }

    @PatchMapping("/admin/home/carousel")
    public Result<Void> toggle(@RequestParam boolean enabled) {
        service.toggle(enabled);
        return Result.ok(null);
    }

    @PostMapping({"/admin/home/carousel/items", "/admin/home/carousel/items/{id}"})
    public Result<Long> save(@PathVariable(required = false) Long id, @RequestParam(required = false) Long revision, @ModelAttribute CarouselForm form) {
        return Result.ok(service.save(id, revision, form));
    }

    @DeleteMapping("/admin/home/carousel/items/{id}")
    public Result<Void> delete(@PathVariable long id, @RequestParam long revision) {
        service.delete(id, revision);
        return Result.ok(null);
    }
}
