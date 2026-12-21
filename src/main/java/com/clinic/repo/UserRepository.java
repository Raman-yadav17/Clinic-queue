package com.clinic.repo;

import com.clinic.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import com.clinic.model.Role;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);

    boolean existsByRole(Role role);

    List<AppUser> findByRoleOrderByName(Role role);
}
