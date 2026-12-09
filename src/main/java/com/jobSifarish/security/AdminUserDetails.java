package com.jobSifarish.security;

import com.jobSifarish.admin.entity.AdminUserModel;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

@Getter
public class AdminUserDetails extends User {

    private final AdminUserModel adminUserModel;

    public AdminUserDetails(AdminUserModel adminUserModel, Collection<? extends GrantedAuthority> authorities) {
        super(
                adminUserModel.getEmailAddress(),
                adminUserModel.getPassword(),
                adminUserModel.isActive() && !adminUserModel.isDeleted(),
                true,
                true,
                !adminUserModel.isUserBlocked(),
                authorities
        );
        this.adminUserModel = adminUserModel;
    }
}
