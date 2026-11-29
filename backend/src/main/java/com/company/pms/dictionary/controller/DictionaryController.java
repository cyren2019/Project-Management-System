package com.company.pms.dictionary.controller;

import com.company.pms.common.enums.DictCategory;
import com.company.pms.dictionary.dto.DictItemDto;
import com.company.pms.dictionary.dto.DictItemRequest;
import com.company.pms.dictionary.service.DictionaryService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class DictionaryController {

    private final DictionaryService dictionaryService;

    @GetMapping("/api/dictionaries")
    public Map<String, List<DictItemDto>> list(@RequestParam(required = false) DictCategory category) {
        if (category == null) {
            return dictionaryService.listEnabled();
        }
        return Map.of(category.name(), dictionaryService.listByCategory(category, true).stream()
                .map(DictItemDto::from).toList());
    }

    @GetMapping("/api/admin/dictionaries")
    public List<DictItemDto> adminList(@RequestParam(required = false) DictCategory category) {
        return dictionaryService.adminList(category);
    }

    @PostMapping("/api/admin/dictionaries")
    public DictItemDto create(@Valid @RequestBody DictItemRequest request) {
        return dictionaryService.create(request);
    }

    @PutMapping("/api/admin/dictionaries/{id}")
    public DictItemDto update(@PathVariable Long id, @Valid @RequestBody DictItemRequest request) {
        return dictionaryService.update(id, request);
    }

    @DeleteMapping("/api/admin/dictionaries/{id}")
    public void delete(@PathVariable Long id) {
        dictionaryService.delete(id);
    }
}
