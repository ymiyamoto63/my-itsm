package com.example.backend.integration.notification.domain;

import com.example.backend.platform.identity.domain.SetupPurpose;
import com.example.backend.platform.identity.domain.SignUpRequested;

public final class SignUpNotice {

    private SignUpNotice() {}

    public static Mail of(SignUpRequested signUp) {
        String body = """
                %s さん

                サービスデスクのアカウントを作りました。次のリンクを開いてパスワードを決めると、ポータルで依頼を出したり、依頼の状況を見たりできます。リンクは %d 時間有効です。
                心当たりがないときは、このメールを無視してください。

                %s
                """.formatted(
                signUp.user().displayName(), SetupPurpose.SIGN_UP.validity().toHours(), signUp.link());
        return new Mail(signUp.user().email(), null, "アカウントの登録", body);
    }
}
