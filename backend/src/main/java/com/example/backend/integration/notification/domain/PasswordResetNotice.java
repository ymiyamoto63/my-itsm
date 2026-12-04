package com.example.backend.integration.notification.domain;

import com.example.backend.platform.identity.domain.PasswordResetRequested;
import com.example.backend.platform.identity.domain.SetupPurpose;

public final class PasswordResetNotice {

    private PasswordResetNotice() {}

    public static Mail of(PasswordResetRequested reset) {
        String body = """
                %s さん

                パスワードの再設定を受け付けました。次のリンクを開いて、新しいパスワードを決めてください。リンクは %d 時間有効です。
                心当たりがないときは、このメールを無視してください。パスワードは変わりません。

                %s
                """.formatted(
                        reset.user().displayName(),
                        SetupPurpose.PASSWORD_RESET.validity().toHours(),
                        reset.link());
        return new Mail(reset.user().email(), null, "パスワードの再設定", body);
    }
}
