package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.Invitation;
import java.net.URI;

record InvitationResponse(AccountResponse user, URI link) {

    static InvitationResponse of(Invitation invitation) {
        return new InvitationResponse(AccountResponse.of(invitation.account()), invitation.link());
    }
}
