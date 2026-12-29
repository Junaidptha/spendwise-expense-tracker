package com.spendwise.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** User doubles as the Spring Security "UserDetails", so check what Spring Security will see. */
class UserTest {

    private final User user = new User("Asha", "asha@test.com", "HASHED");

    @Test
    void usernameIsTheEmail() {
        assertThat(user.getUsername()).isEqualTo("asha@test.com");
        assertThat(user.getEmail()).isEqualTo("asha@test.com");
    }

    @Test
    void passwordIsTheStoredHash() {
        assertThat(user.getPassword()).isEqualTo("HASHED");
    }

    @Test
    void accountIsAlwaysActive_andHasNoRoles() {
        assertThat(user.isEnabled()).isTrue();
        assertThat(user.isAccountNonExpired()).isTrue();
        assertThat(user.isAccountNonLocked()).isTrue();
        assertThat(user.isCredentialsNonExpired()).isTrue();
        assertThat(user.getAuthorities()).isEmpty();
    }

    @Test
    void createdAtIsSetAutomatically() {
        assertThat(user.getCreatedAt()).isNotNull();
    }
}
