package com.pulse.web;

import com.pulse.dto.ApiTestingDtos.AddItemsRequest;
import com.pulse.dto.ApiTestingDtos.ApiRunResponse;
import com.pulse.dto.ApiTestingDtos.ApiRunSummary;
import com.pulse.dto.ApiTestingDtos.CollectionDetail;
import com.pulse.dto.ApiTestingDtos.CollectionRequest;
import com.pulse.dto.ApiTestingDtos.CollectionResponse;
import com.pulse.dto.ApiTestingDtos.RunCollectionRequest;
import com.pulse.service.ApiTestingService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 接口用例集合与运行记录。 */
@RestController
@RequestMapping("/api/api-collections")
@RequiredArgsConstructor
public class ApiCollectionController {

    private final ApiTestingService service;

    @GetMapping
    public List<CollectionResponse> list() {
        return service.listCollections();
    }

    @GetMapping("/{id}")
    public CollectionDetail get(@PathVariable String id) {
        return service.getCollection(id);
    }

    @PostMapping
    public CollectionResponse create(@Valid @RequestBody CollectionRequest req) {
        return service.createCollection(req);
    }

    @PutMapping("/{id}")
    public CollectionResponse update(@PathVariable String id, @Valid @RequestBody CollectionRequest req) {
        return service.updateCollection(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        service.deleteCollection(id);
    }

    @PostMapping("/{id}/items")
    public CollectionDetail addItems(@PathVariable String id, @RequestBody AddItemsRequest req) {
        return service.addItems(id, req);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public void removeItem(@PathVariable String id, @PathVariable String itemId) {
        service.removeItem(id, itemId);
    }

    @PostMapping("/{id}/run")
    public ApiRunResponse run(@PathVariable String id, @RequestBody(required = false) RunCollectionRequest req) {
        return service.runCollection(id, req);
    }

    @GetMapping("/runs")
    public List<ApiRunSummary> runs(@RequestParam(required = false) String collectionId) {
        return service.listRuns(collectionId);
    }
}
