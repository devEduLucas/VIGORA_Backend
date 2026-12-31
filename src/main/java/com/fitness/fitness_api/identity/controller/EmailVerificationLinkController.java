package com.fitness.fitness_api.identity.controller;

import com.fitness.fitness_api.identity.service.EmailVerificationService;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/email/verification/link")
public class EmailVerificationLinkController {

    private static final String APP_RETURN_LINK = "vigora://verify-email?verified=true";

    private final EmailVerificationService emailVerificationService;

    public EmailVerificationLinkController(EmailVerificationService emailVerificationService) {
        this.emailVerificationService = emailVerificationService;
    }

    /**
     * Renders a confirmation page without consuming the token. Email security
     * scanners often preview links automatically, so verification only happens
     * after the user explicitly submits the confirmation form.
     */
    @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> showConfirmation(
            @RequestParam(name = "token", required = false) String token) {
        if (token == null || token.isBlank()) {
            return html(HttpStatus.BAD_REQUEST, page(
                "Link incompleto",
                "Não encontramos o código de confirmação neste endereço. Solicite um novo e-mail pelo aplicativo."
            ));
        }

        return html(HttpStatus.OK, confirmationPage(token));
    }

    @PostMapping(
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = MediaType.TEXT_HTML_VALUE
    )
    public ResponseEntity<String> confirm(@RequestParam("token") String token) {
        try {
            emailVerificationService.confirmEmail(token);
            return html(HttpStatus.OK, successPage());
        } catch (ApiException exception) {
            return html(exception.getStatus(), page(
                "Não foi possível confirmar",
                exception.getMessage()
            ));
        }
    }

    private static String confirmationPage(String token) {
        return """
            <!doctype html>
            <html lang="pt-BR">
              <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="dark">
                <title>Confirmar e-mail | VIGORA</title>
                %s
              </head>
              <body>
                <main class="shell">
                  <section class="card">
                    %s
                    <span class="eyebrow">SUA JORNADA COMEÇA AQUI</span>
                    <h1>Vamos confirmar seu e-mail?</h1>
                    <p>Toque no botão abaixo para validar seu endereço e ativar sua conta VIGORA.</p>
                    <form method="post" action="/api/v1/auth/email/verification/link">
                      <input type="hidden" name="token" value="%s">
                      <button type="submit">Confirmar meu e-mail</button>
                    </form>
                    <p class="note">Por segurança, este link pode ser utilizado uma única vez e expira em pouco tempo. Se você não solicitou a criação da conta, basta fechar esta página.</p>
                  </section>
                </main>
              </body>
            </html>
            """.formatted(styles(), brand(), escapeHtml(token));
    }

    private static String successPage() {
        return """
            <!doctype html>
            <html lang="pt-BR">
              <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="dark">
                <title>E-mail confirmado | VIGORA</title>
                %s
              </head>
              <body>
                <main class="shell">
                  <section class="card">
                    %s
                    <div class="success-mark" aria-hidden="true">✓</div>
                    <span class="eyebrow">MISSÃO CONCLUÍDA</span>
                    <h1>Seu e-mail está confirmado!</h1>
                    <p>Sua conta VIGORA está pronta. Volte ao aplicativo para entrar e acompanhar sua evolução.</p>
                    <a class="button" href="%s">Abrir VIGORA</a>
                    <p class="note">Se o aplicativo não abrir automaticamente, retorne a ele manualmente. Você já pode fechar esta página.</p>
                  </section>
                </main>
              </body>
            </html>
            """.formatted(styles(), brand(), APP_RETURN_LINK);
    }

    private static String page(String title, String message) {
        return """
            <!doctype html>
            <html lang="pt-BR">
              <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="dark">
                <title>%s | VIGORA</title>
                %s
              </head>
              <body>
                <main class="shell">
                  <section class="card">
                    %s
                    <span class="eyebrow">CONFIRMAÇÃO DE E-MAIL</span>
                    <h1>%s</h1>
                    <p>%s</p>
                    <a class="button secondary" href="vigora://">Voltar ao VIGORA</a>
                  </section>
                </main>
              </body>
            </html>
            """.formatted(escapeHtml(title), styles(), brand(), escapeHtml(title), escapeHtml(message));
    }

    private static String brand() {
        return """
            <header class="brand">
              <span class="brand-mark">V</span>
              <span>
                <strong>VIGORA</strong>
                <small>FITNESS · NUTRIÇÃO · EVOLUÇÃO · TREINO</small>
              </span>
            </header>
            """;
    }

    private static String styles() {
        return """
            <style>
              :root { color-scheme: dark; }
              * { box-sizing: border-box; }
              body { margin: 0; min-height: 100vh; background: #07100b; color: #f5f7f4; font-family: Arial, Helvetica, sans-serif; }
              .shell { min-height: 100vh; display: grid; place-items: center; padding: 28px 16px; background: radial-gradient(ellipse at 12% 0%, rgba(91,145,43,.22), transparent 42%); }
              .card { width: min(100%, 560px); padding: 34px; border: 1px solid #26392b; border-radius: 22px; background: #0d1711; box-shadow: 0 24px 80px rgba(0,0,0,.35); }
              .brand { display: flex; align-items: center; gap: 12px; padding-bottom: 24px; margin-bottom: 32px; border-bottom: 1px solid #203126; }
              .brand-mark { display: grid; place-items: center; width: 42px; height: 42px; border-radius: 12px; background: #a8f238; color: #07100b; font-size: 27px; font-weight: 900; }
              .brand strong { display: block; font-size: 22px; letter-spacing: 2px; }
              .brand small { display: block; margin-top: 4px; color: #9bad9c; font-size: 9px; letter-spacing: 1.3px; }
              .eyebrow { display: inline-block; color: #b7f56a; font-size: 10px; font-weight: 800; letter-spacing: 1.5px; }
              h1 { margin: 16px 0 12px; color: #fff; font-size: clamp(27px, 7vw, 36px); line-height: 1.14; letter-spacing: -.8px; }
              p { margin: 0; color: #c7d2c8; font-size: 15px; line-height: 1.7; }
              form { margin: 28px 0 22px; }
              button, .button { display: inline-flex; width: 100%; min-height: 54px; align-items: center; justify-content: center; border: 0; border-radius: 12px; padding: 15px 22px; background: #a8f238; color: #07100b; text-decoration: none; font-size: 15px; font-weight: 800; cursor: pointer; }
              .button.secondary { margin-top: 26px; border: 1px solid #38512a; background: #142218; color: #b7f56a; }
              .note { margin-top: 22px; color: #849486; font-size: 12px; line-height: 1.65; }
              .success-mark { display: grid; place-items: center; width: 54px; height: 54px; margin-bottom: 22px; border-radius: 50%; background: #a8f238; color: #07100b; font-size: 30px; font-weight: 900; }
              @media (max-width: 480px) { .card { padding: 26px 22px; } }
            </style>
            """;
    }

    private static String escapeHtml(String value) {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }

    private static ResponseEntity<String> html(HttpStatus status, String body) {
        return ResponseEntity.status(status)
            .contentType(MediaType.TEXT_HTML)
            .header(HttpHeaders.CACHE_CONTROL, "no-store, max-age=0")
            .header("X-Content-Type-Options", "nosniff")
            .header("Content-Security-Policy",
                "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'")
            .body(body);
    }
}
