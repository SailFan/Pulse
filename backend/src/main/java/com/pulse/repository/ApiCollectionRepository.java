package com.pulse.repository;

import com.pulse.domain.ApiCollection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiCollectionRepository extends JpaRepository<ApiCollection, String> {

    List<ApiCollection> findAllByOrderByCreatedAtDesc();
}
