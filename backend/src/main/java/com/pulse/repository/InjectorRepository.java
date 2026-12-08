package com.pulse.repository;

import com.pulse.domain.Injector;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InjectorRepository extends JpaRepository<Injector, String> {

    List<Injector> findAllByOrderByCreatedAtDesc();
}
