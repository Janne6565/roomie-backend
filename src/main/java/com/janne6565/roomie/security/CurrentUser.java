package com.janne6565.roomie.security;

import com.janne6565.roomie.model.exception.UnauthorizedException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Reads the caller from the security context; the filter chain has already authenticated it. */
@Component
public class CurrentUser {

    public UUID id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof RoomieAuthentication roomie) {
            return roomie.getPrincipal();
        }
        throw new UnauthorizedException("Not signed in");
    }
}
