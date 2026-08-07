package com.familyvault.auth.security;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.familyvault.auth.domain.RoleName;
import com.familyvault.auth.domain.User;
import com.familyvault.auth.repository.FamilyMemberRepository;
import com.familyvault.auth.repository.UserRepository;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final FamilyMemberRepository familyMemberRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserRepository userRepository,
            FamilyMemberRepository familyMemberRepository
    ) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.familyMemberRepository = familyMemberRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(7);
        if (!jwtService.isTokenValid(token) || SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        Claims claims = jwtService.parseClaims(token);
        UUID userId = UUID.fromString(claims.getSubject());

        userRepository.findById(userId).ifPresent(user -> {
            List<RoleName> roles = familyMemberRepository.findByUserIdWithFamilyAndRole(user.getId()).stream()
                    .map(member -> member.getRole().getName())
                    .distinct()
                    .toList();
            setAuthentication(request, user, roles);
        });

        filterChain.doFilter(request, response);
    }

    private void setAuthentication(HttpServletRequest request, User user, List<RoleName> roles) {
        UserPrincipal principal = UserPrincipal.from(user, roles);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities()
        );
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
