package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.user.BIUserSummary;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.Optional;

public interface UserService extends UserDetailsService {

    Optional<BIUserSummary> findUserSummaryByEmail(String email);

}
