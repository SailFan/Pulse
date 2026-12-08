package com.pulse.repository;

import com.pulse.domain.ApiRun;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiRunRepository extends JpaRepository<ApiRun, String> {

    List<ApiRun> findTop50ByOrderByCreatedAtDesc();

    List<ApiRun> findTop50ByCollectionIdOrderByCreatedAtDesc(String collectionId);

    void deleteByCollectionId(String collectionId);
}
