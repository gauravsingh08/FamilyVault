package com.familyvault.auth.security;

import java.util.List;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.familyvault.auth.domain.RoleName;
import com.familyvault.auth.domain.User;
import com.familyvault.auth.repository.FamilyMemberRepository;
import com.familyvault.auth.repository.UserRepository;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final FamilyMemberRepository familyMemberRepository;

    public CustomUserDetailsService(UserRepository userRepository, FamilyMemberRepository familyMemberRepository) {
        this.userRepository = userRepository;
        this.familyMemberRepository = familyMemberRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByEmailIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        List<RoleName> roles = familyMemberRepository.findByUserIdWithFamilyAndRole(user.getId()).stream()
                .map(member -> member.getRole().getName())
                .distinct()
                .toList();

        return UserPrincipal.from(user, roles);
    }
}
