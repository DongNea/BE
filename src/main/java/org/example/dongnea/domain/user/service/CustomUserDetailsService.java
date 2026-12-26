package org.example.dongnea.domain.user.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String userId) {
        try {
            return loadUserById(Long.valueOf(userId));
        } catch (NumberFormatException e) {
            throw new UsernameNotFoundException("존재하지 않는 사용자입니다.");
        }
    }

    public UserDetails loadUserById(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("존재하지 않는 사용자입니다."));

        return org.springframework.security.core.userdetails.User.builder()
                .username(String.valueOf(user.getId()))
                .password("")
                .build();
    }
}
