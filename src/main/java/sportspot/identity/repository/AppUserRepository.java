package sportspot.identity.repository;

import org.springframework.data.repository.CrudRepository;
import sportspot.identity.model.AppUser;

import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends CrudRepository<AppUser, UUID> {
    Optional<AppUser> findByEmail(String email);
    boolean existsByEmail(String email);
}
