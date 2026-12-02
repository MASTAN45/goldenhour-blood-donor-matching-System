package com.lifelink.service;

import com.lifelink.entity.EmailOutbox;
import com.lifelink.entity.EmailType;
import com.lifelink.entity.Hospital;
import com.lifelink.entity.User;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies Control 06 output safety:
 * - CSV formula injection prefixes (=, +, -, @, tab, CR) are neutralized with leading quote
 * - Email HTML templates escape injected tags/attributes in names, reasons, URLs, and addresses
 */
class CsvExportAndTemplateXssTest {

    @Test
    void neutralizesCsvFormulaPrefixesAndEscapesQuotesAndCommas() {
        assertThat(AdminService.neutralizeCsvCell("=CMD('calc')")).isEqualTo("'=CMD('calc')");
        assertThat(AdminService.neutralizeCsvCell("+1+1")).isEqualTo("'+1+1");
        assertThat(AdminService.neutralizeCsvCell("-2+3")).isEqualTo("'-2+3");
        assertThat(AdminService.neutralizeCsvCell("@SUM(A1:A2)")).isEqualTo("'@SUM(A1:A2)");
        assertThat(AdminService.neutralizeCsvCell("\t=1+1")).isEqualTo("'\t=1+1");
        assertThat(AdminService.neutralizeCsvCell("  =cmd()")).isEqualTo("'  =cmd()");
        assertThat(AdminService.neutralizeCsvCell("=1,2")).isEqualTo("\"'=1,2\"");
        assertThat(AdminService.neutralizeCsvCell("Normal, \"City\"")).isEqualTo("\"Normal, \"\"City\"\"\"");
        assertThat(AdminService.neutralizeCsvCell(null)).isEqualTo("");
    }

    @Test
    void emailTemplatesEscapeScriptTagsAndQuotesInInterpolatedValues() {
        EmailTemplateService service = new EmailTemplateService();
        String xssPayload = "\"><script>alert(1)</script>";

        User user = User.builder().email("user@gmail.com").build();
        Hospital hospital = Hospital.builder()
                .name("Hospital " + xssPayload)
                .address("Road " + xssPayload)
                .city("Ongole")
                .phone("9876543210")
                .build();

        EmailOutbox rejected = EmailOutbox.builder()
                .emailType(EmailType.HOSPITAL_REJECTED)
                .user(user)
                .lastError(xssPayload)
                .build();
        Map<String, String> rejectedRendered = service.render(rejected, "https://goldenhour.app/" + xssPayload);
        assertThat(rejectedRendered.get("html")).doesNotContain("<script>");
        assertThat(rejectedRendered.get("html")).contains("&lt;script&gt;");

        EmailOutbox reset = EmailOutbox.builder()
                .emailType(EmailType.PASSWORD_RESET)
                .user(user)
                .providerMessageId("https://goldenhour.app/reset#token=" + xssPayload)
                .build();
        Map<String, String> resetRendered = service.render(reset, "https://goldenhour.app");
        assertThat(resetRendered.get("html")).doesNotContain("<script>");
        assertThat(resetRendered.get("html")).contains("&lt;script&gt;");

        EmailOutbox alert = EmailOutbox.builder()
                .emailType(EmailType.REQUEST_ALERT_CRITICAL)
                .user(user)
                .request(com.lifelink.entity.BloodRequest.builder()
                        .hospital(hospital)
                        .bloodGroupNeeded(com.lifelink.entity.BloodGroup.O_NEGATIVE)
                        .unitsNeeded(1)
                        .urgency(com.lifelink.entity.Urgency.CRITICAL)
                        .build())
                .build();
        Map<String, String> alertRendered = service.render(alert, "https://goldenhour.app");
        assertThat(alertRendered.get("html")).doesNotContain("<script>");
    }
}
