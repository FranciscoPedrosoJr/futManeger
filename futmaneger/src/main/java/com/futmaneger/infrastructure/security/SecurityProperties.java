package com.futmaneger.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "futmaneger.security")
public class SecurityProperties {
    private boolean requireAdmin = true;
    private String adminEmail;
    private String adminName = "Administrador";
    private String adminPassword;

    public boolean isRequireAdmin() {
        return requireAdmin;
    }

    public void setRequireAdmin(boolean requireAdmin) {
        this.requireAdmin = requireAdmin;
    }

    public String getAdminEmail() {
        return adminEmail;
    }

    public void setAdminEmail(String adminEmail) {
        this.adminEmail = adminEmail;
    }

    public String getAdminName() {
        return adminName;
    }

    public void setAdminName(String adminName) {
        this.adminName = adminName;
    }

    public String getAdminPassword() {
        return adminPassword;
    }

    public void setAdminPassword(String adminPassword) {
        this.adminPassword = adminPassword;
    }
}
