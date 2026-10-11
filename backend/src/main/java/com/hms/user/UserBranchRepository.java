package com.hms.user;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface UserBranchRepository extends JpaRepository<UserBranch, UUID> {
}