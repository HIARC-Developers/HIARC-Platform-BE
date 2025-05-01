package com.hiarc.Hiting.domain.admin.entity;

public enum StudentRole {
    MEMBER,
    ADMIN;

    public String getRoleName() {
        return "ROLE_" + this.name();
    }
}
