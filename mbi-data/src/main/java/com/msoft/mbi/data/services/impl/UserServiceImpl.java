package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.data.User;
import com.msoft.mbi.data.api.dtos.user.BIUserSummary;
import com.msoft.mbi.data.repositories.BIUserRepository;
import com.msoft.mbi.data.services.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@org.springframework.transaction.annotation.Transactional(readOnly = true)
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final BIUserRepository userRepository;
    private final com.msoft.mbi.data.security.AccessPolicy access;

    @Override
    public Optional<BIUserSummary> findUserSummaryByEmail(String email) {
        userRepository.findByEmail(email).ifPresent(user -> access.requireCompany(user.getBiCompany().getId()));
        return this.userRepository.findUserSummaryByEmail(email).map(summary ->
                new com.msoft.mbi.data.api.dtos.user.UserSummarySnapshot(summary.getEmail(), summary.getIsActive(),
                        summary.getBiUserGroupByUserGroup().getRoleCode()));
    }

    @Override
    public User loadUserByUsername(String username) throws UsernameNotFoundException {

        return userRepository.findUserSummaryByEmail(username)
                .map(User::new)
                .orElseThrow(()-> new UsernameNotFoundException("User not found"));
    }
}
