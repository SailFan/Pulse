package com.pulse.repository;

import com.pulse.domain.ApiDirectory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiDirectoryRepository extends JpaRepository<ApiDirectory, String> {

    List<ApiDirectory> findByServiceIdOrderBySortAsc(String serviceId);

    java.util.Optional<ApiDirectory> findByServiceIdAndName(String serviceId, String name);

    void deleteByServiceId(String serviceId);
}
