package com.example.backend.notification.domain;

import com.example.backend.identity.domain.AdministratorInvited;
import com.example.backend.identity.domain.SetupPurpose;

public final class AdministratorInvitationNotice {

    private AdministratorInvitationNotice() {}

    public static Mail of(AdministratorInvited invitation) {
        String body = """
                %s さん

                あなたを管理者として、新しいサービスデスクを用意しました。
                次のリンクを開いてパスワードを決めると、サインインできます。リンクは %d 日間有効です。

                %s
                """.formatted(
                        invitation.invited().displayName(),
                        SetupPurpose.INVITATION.validity().toDays(),
                        invitation.link());
        return new Mail(invitation.invited().email(), null, "サービスデスクの管理者への招待", body);
    }
}
