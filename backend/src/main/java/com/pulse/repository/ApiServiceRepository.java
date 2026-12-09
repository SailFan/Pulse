package com.pulse.repository;

import com.pulse.domain.ApiService;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiServiceRepository extends JpaRepository<ApiService, String> {

    List<ApiService> findAllByOrderByCreatedAtAsc();
}
