package com.pulse.repository;

import com.pulse.domain.ApiCollectionItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiCollectionItemRepository extends JpaRepository<ApiCollectionItem, String> {

    List<ApiCollectionItem> findByCollectionIdOrderBySeqAsc(String collectionId);

    void deleteByCollectionId(String collectionId);

    void deleteByApiId(String apiId);

    long countByCollectionId(String collectionId);
}
