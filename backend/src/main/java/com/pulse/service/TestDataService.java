package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.TestData;
import com.pulse.dto.TestDataDtos.CreateTestDataRequest;
import com.pulse.dto.TestDataDtos.TestDataDetail;
import com.pulse.dto.TestDataDtos.TestDataResponse;
import com.pulse.repository.TestDataRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TestDataService {

    private final TestDataRepository testDataRepository;

    public List<TestDataResponse> list() {
        return testDataRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public TestDataDetail get(String id) {
        TestData d = findById(id);
        return new TestDataDetail(d.getId(), d.getName(), d.getDescription(), d.getDataType(),
                d.getContent(), d.getCreatedAt(), d.getUpdatedAt());
    }

    public TestDataResponse create(CreateTestDataRequest req) {
        Instant now = Instant.now();
        TestData d = TestData.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .description(req.description())
                .dataType(normalizeType(req.dataType()))
                .content(req.content())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return toResponse(testDataRepository.save(d));
    }

    public TestDataResponse update(String id, CreateTestDataRequest req) {
        TestData d = findById(id);
        d.setName(req.name());
        d.setDescription(req.description());
        d.setDataType(normalizeType(req.dataType()));
        d.setContent(req.content());
        d.setUpdatedAt(Instant.now());
        return toResponse(testDataRepository.save(d));
    }

    public void delete(String id) {
        testDataRepository.delete(findById(id));
    }

    private TestData findById(String id) {
        return testDataRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("测试数据不存在: " + id));
    }

    private static String normalizeType(String t) {
        String v = t == null ? "" : t.trim().toUpperCase();
        return List.of("CSV", "JSON", "TEXT").contains(v) ? v : "TEXT";
    }

    private TestDataResponse toResponse(TestData d) {
        int len = d.getContent() == null ? 0 : d.getContent().length();
        return new TestDataResponse(d.getId(), d.getName(), d.getDescription(), d.getDataType(),
                len, d.getCreatedAt(), d.getUpdatedAt());
    }
}
