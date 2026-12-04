package com.example.backend.integration.notification.domain;

import com.example.backend.platform.identity.domain.InvitationIssued;
import com.example.backend.platform.identity.domain.SetupPurpose;

public final class InvitationNotice {

    private InvitationNotice() {}

    public static Mail of(InvitationIssued invitation) {
        String body = """
                %s さん

                %s さんが、あなたをサービスデスクに招待しました。
                次のリンクを開いてパスワードを決めると、サインインできます。リンクは %d 日間有効です。

                %s
                """.formatted(
                        invitation.invited().displayName(),
                        invitation.inviter().displayName(),
                        SetupPurpose.INVITATION.validity().toDays(),
                        invitation.link());
        return new Mail(invitation.invited().email(), null, "サービスデスクへの招待", body);
    }
}
