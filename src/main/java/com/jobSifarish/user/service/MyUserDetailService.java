package com.jobSifarish.user.service;

import com.jobSifarish.security.role.Role;
import com.jobSifarish.security.CustomUserDetails;
import com.jobSifarish.security.UserAccountValidator;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MyUserDetailService implements UserDetailsService {

    private final UserDAO userDAO;
    private final UserAccountValidator accountValidator;

    @Override
    public UserDetails loadUserByUsername(String username) {
        UserDO userDO = userDAO.findByEmailAddress(username);
        if (userDO == null) {
            throw new UsernameNotFoundException("Invalid email address or password");
        }

        accountValidator.validateAccountStatus(userDO);

        Role role = userDO.getUserRole() != null ? userDO.getUserRole() : Role.USER;
        List<GrantedAuthority> authorities = Collections.singletonList(new SimpleGrantedAuthority(role.getAuthority()));

        return new CustomUserDetails(userDO, authorities);
    }
}
