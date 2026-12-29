package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spendwise.dto.AuthResponse;
import com.spendwise.dto.LoginRequest;
import com.spendwise.dto.RegisterRequest;
import com.spendwise.entity.User;
import com.spendwise.exception.DuplicateResourceException;
import com.spendwise.exception.InvalidCredentialsException;
import com.spendwise.repository.UserRepository;
import com.spendwise.security.JwtService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Pure unit test: all collaborators are Mockito mocks, so no Spring and no database. */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock DefaultCategoryService defaultCategoryService;
    @InjectMocks AuthService authService;

    @Test
    void register_savesUserWithHashedPasswordAndCreatesDefaultCategories() {
        when(userRepository.existsByEmail("asha@test.com")).thenReturn(false);
        when(passwordEncoder.encode("Password1")).thenReturn("HASHED");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateToken("asha@test.com")).thenReturn("TOKEN");

        AuthResponse response = authService.register(new RegisterRequest(" Asha ", "  ASHA@Test.com ", "Password1"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPassword()).isEqualTo("HASHED"); // never the plain password
        assertThat(saved.getValue().getEmail()).isEqualTo("asha@test.com"); // trimmed + lower case
        assertThat(saved.getValue().getName()).isEqualTo("Asha");
        verify(defaultCategoryService).createDefaultCategories(saved.getValue());
        assertThat(response.token()).isEqualTo("TOKEN");
    }

    @Test
    void register_duplicateEmail_throwsAndSavesNothing() {
        when(userRepository.existsByEmail("asha@test.com")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> authService.register(new RegisterRequest("Asha", "asha@test.com", "Password1")));

        verify(userRepository, never()).save(any());
        verify(defaultCategoryService, never()).createDefaultCategories(any());
    }

    @Test
    void login_correctPassword_returnsToken() {
        User user = new User("Asha", "asha@test.com", "HASHED");
        when(userRepository.findByEmail("asha@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password1", "HASHED")).thenReturn(true);
        when(jwtService.generateToken("asha@test.com")).thenReturn("TOKEN");

        AuthResponse response = authService.login(new LoginRequest("Asha@test.com", "Password1"));

        assertThat(response.token()).isEqualTo("TOKEN");
        assertThat(response.name()).isEqualTo("Asha");
    }

    @Test
    void login_wrongPassword_throwsInvalidCredentials() {
        User user = new User("Asha", "asha@test.com", "HASHED");
        when(userRepository.findByEmail("asha@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "HASHED")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("asha@test.com", "wrong")));
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void login_unknownEmail_throwsInvalidCredentials() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("nobody@test.com", "Password1")));
    }
}
