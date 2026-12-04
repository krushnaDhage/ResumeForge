package com.resumeforge.profile;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MasterProfileRepository extends JpaRepository<MasterProfile, Long> {
    Optional<MasterProfile> findFirstByActiveTrueOrderByUpdatedAtDesc();
}
