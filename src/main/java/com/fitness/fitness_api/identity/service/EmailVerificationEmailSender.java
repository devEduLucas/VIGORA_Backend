package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.security.EmailVerificationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class EmailVerificationEmailSender {

    private final BrevoEmailClient brevoEmailClient;
    private final EmailVerificationProperties properties;

    public EmailVerificationEmailSender(
            BrevoEmailClient brevoEmailClient,
            EmailVerificationProperties properties) {
        this.brevoEmailClient = brevoEmailClient;
        this.properties = properties;
    }

    public boolean isAvailable() {
        return brevoEmailClient.isAvailable() && properties.hasLinkConfiguration();
    }

    public void sendVerificationLink(String recipient, String displayName, String rawToken) {
        if (!isAvailable()) {
            throw new EmailDeliveryException("Brevo email verification delivery is not configured.");
        }

        String link = UriComponentsBuilder.fromUriString(properties.verificationUrl())
            .queryParam("token", rawToken)
            .build()
            .encode()
            .toUriString();

        String safeName = displayName == null || displayName.isBlank()
            ? "atleta"
            : displayName.trim();
        String textMessage = """
            Olá, %s!

            Estamos felizes em ter você com a gente. Falta apenas confirmar seu endereço de e-mail para ativar sua conta VIGORA.

            Confirme seu e-mail por este endereço seguro:
            %s

            Depois da confirmação, volte ao aplicativo VIGORA para continuar sua jornada.
            Por segurança, o link expira em pouco tempo e só pode ser utilizado uma única vez.

            Se você não criou uma conta no VIGORA, ignore esta mensagem.
            """.formatted(safeName, link);

        String htmlMessage = buildHtmlMessage(safeName, link);

        brevoEmailClient.send(
            properties.mailFrom(),
            recipient,
            "Confirme seu e-mail e comece sua evolução | VIGORA",
            textMessage,
            htmlMessage
        );
    }

    private static String buildHtmlMessage(String name, String link) {
        String safeName = escapeHtml(name);
        String safeLink = escapeHtml(link);

        return """
            <!doctype html>
            <html lang="pt-BR">
              <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="dark">
                <title>Confirme seu e-mail | VIGORA</title>
              </head>
              <body style="margin:0;padding:0;background:#07100b;font-family:Arial,Helvetica,sans-serif;color:#f5f7f4;">
                <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">
                  Falta um passo para ativar sua conta VIGORA e acompanhar sua evolução.
                </div>
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background:#07100b;padding:36px 12px;">
                  <tr>
                    <td align="center">
                      <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="max-width:600px;background:#0d1711;border:1px solid #203126;border-radius:22px;overflow:hidden;">
                        <tr>
                          <td style="padding:28px 34px 24px;border-bottom:1px solid #203126;">
                            <table role="presentation" cellspacing="0" cellpadding="0" border="0">
                              <tr>
                                <td valign="middle" style="width:42px;height:42px;border-radius:12px;background:#a8f238;color:#07100b;text-align:center;font-size:27px;font-weight:900;line-height:42px;">V</td>
                                <td valign="middle" style="padding-left:12px;">
                                  <div style="font-size:22px;font-weight:900;letter-spacing:2px;color:#ffffff;">VIGORA</div>
                                  <div style="padding-top:4px;font-size:9px;letter-spacing:1.5px;color:#9bad9c;">FITNESS · NUTRIÇÃO · EVOLUÇÃO · TREINO</div>
                                </td>
                              </tr>
                            </table>
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:38px 34px 34px;">
                            <div style="display:inline-block;padding:7px 11px;border:1px solid #38512a;border-radius:30px;color:#b7f56a;font-size:10px;font-weight:800;letter-spacing:1.5px;">SUA JORNADA COMEÇA AQUI</div>
                            <h1 style="margin:20px 0 12px;font-size:30px;line-height:1.2;letter-spacing:-0.7px;color:#ffffff;">Só falta confirmar seu e-mail.</h1>
                            <p style="margin:0 0 18px;font-size:16px;line-height:1.7;color:#c7d2c8;">Olá, <strong style="color:#ffffff;">%s</strong>! Estamos felizes em ter você com a gente. Confirme seu endereço para ativar sua conta e continuar sua evolução com o VIGORA.</p>
                            <table role="presentation" cellspacing="0" cellpadding="0" border="0" style="margin:28px 0;">
                              <tr>
                                <td align="center" bgcolor="#a8f238" style="border-radius:12px;">
                                  <a href="%s" style="display:inline-block;padding:16px 28px;color:#07100b;text-decoration:none;font-size:15px;font-weight:800;">Confirmar meu e-mail</a>
                                </td>
                              </tr>
                            </table>
                            <div style="padding:16px 18px;background:#111f16;border:1px solid #26392b;border-radius:13px;">
                              <p style="margin:0 0 7px;font-size:12px;font-weight:800;color:#dce8dc;">O que acontece depois?</p>
                              <p style="margin:0;font-size:12px;line-height:1.65;color:#a9b9aa;">Você verá a confirmação nesta página e poderá tocar em “Abrir VIGORA” para voltar ao aplicativo.</p>
                            </div>
                            <p style="margin:24px 0 8px;font-size:11px;line-height:1.6;color:#9bad9c;">Se o botão não funcionar, copie e cole este endereço no navegador:</p>
                            <p style="margin:0;word-break:break-all;font-size:11px;line-height:1.6;"><a href="%s" style="color:#b7f56a;text-decoration:underline;">%s</a></p>
                            <p style="margin:24px 0 0;font-size:11px;line-height:1.6;color:#849486;">Por segurança, este link expira em pouco tempo e só pode ser utilizado uma única vez. Se você não criou uma conta no VIGORA, ignore esta mensagem.</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:20px 34px;border-top:1px solid #203126;text-align:center;">
                            <p style="margin:0;font-size:10px;line-height:1.6;letter-spacing:1px;color:#718174;">FORÇA PARA COMEÇAR. CONSISTÊNCIA PARA EVOLUIR.</p>
                            <p style="margin:8px 0 0;font-size:10px;color:#627164;">© VIGORA · FITNESS, NUTRIÇÃO E EVOLUÇÃO</p>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                </table>
              </body>
            </html>
            """.formatted(safeName, safeLink, safeLink, safeLink);
    }

    private static String escapeHtml(String value) {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
}
