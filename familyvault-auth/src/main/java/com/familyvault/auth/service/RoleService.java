package com.familyvault.auth.service;

import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.familyvault.auth.domain.Role;
import com.familyvault.auth.domain.RoleName;
import com.familyvault.auth.repository.RoleRepository;

@Service
public class RoleService {

    private final RoleRepository roleRepository;

    public RoleService(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Transactional(readOnly = true)
    public List<Role> listRoles() {
        return roleRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<RoleName> listRoleNames() {
        return Arrays.asList(RoleName.values());
    }
}
