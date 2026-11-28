package com.jobSifarish.security;

import com.jobSifarish.user.entity.UserDO;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

@Getter
public class CustomUserDetails extends User {

    private final UserDO userDO;

    public CustomUserDetails(UserDO userDO, Collection<? extends GrantedAuthority> authorities) {
        super(userDO.getEmailAddress(), userDO.getPassword(), authorities);
        this.userDO = userDO;
    }
}
