package net.innoventa.central.repository;

import net.innoventa.central.domain.AiProviderConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiProviderConfigurationRepository extends JpaRepository<AiProviderConfiguration, String> {

    Optional<AiProviderConfiguration> findByApplicationAndActiveTrue(String application);

    List<AiProviderConfiguration> findAllByApplicationOrderByCreatedAtAsc(String application);

}
