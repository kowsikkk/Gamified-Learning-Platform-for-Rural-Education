package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.ParentActivationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ParentActivationTokenRepository extends JpaRepository<ParentActivationToken, Long> {
    Optional<ParentActivationToken> findByTokenHash(String tokenHash);
}
