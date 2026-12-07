package com.janne6565.roomie.model.exception;

import com.janne6565.roomie.model.core.InviteStatus;
import org.springframework.http.HttpStatus;

/** The link exists but cannot be used now: expired, revoked, or the apartment is full. */
public class InviteUnavailableException extends BaseException {

    public InviteUnavailableException(InviteStatus status) {
        super(HttpStatus.CONFLICT, "INVITE_" + status.name(), "Invite link is " + status.name().toLowerCase());
    }
}
