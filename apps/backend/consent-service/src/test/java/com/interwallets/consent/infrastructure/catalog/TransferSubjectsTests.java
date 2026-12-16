package com.interwallets.consent.infrastructure.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferSubjectsTests {

    private final String primary = UUID.randomUUID().toString();
    private final String secondary = UUID.randomUUID().toString();
    private final String reader = UUID.randomUUID().toString();

    @Test
    void limitsEachSubjectToItsOwnPortfolio() {
        var catalog = new ProviderCatalog(new TransferSubjects(true, primary, secondary, reader));

        assertThat(catalog.holder(primary, "sim-b", "B10001")).contains("customer-2");
        assertThat(catalog.holder(secondary, "sim-a", "A-1001")).contains("customer-11");
        assertThat(catalog.holder(reader, "sim-b", "B12001")).contains("customer-22");
        assertThat(catalog.holder(reader, "sim-b", "B10001")).isEmpty();
        assertThat(catalog.ownedAccounts("sim-a", null)).isEmpty();
        assertThat(catalog.ownedAccounts("sim-a", "20000000-0000-4000-8000-000000000001")).isEmpty();
    }

    @Test
    void doesNotAssignAbsentOrDisabledSubjects() {
        var subjects = new TransferSubjects(true, primary, "", "");
        assertThat(subjects.resolve("")).isEqualTo(TransferSubjects.Portfolio.UNKNOWN);
        assertThat(new TransferSubjects(false, primary, "", "").resolve(primary))
                .isEqualTo(TransferSubjects.Portfolio.UNKNOWN);
    }

    @Test
    void rejectsDuplicateSubjectsAcrossAllPortfolios() {
        assertThatIllegalArgumentException().isThrownBy(() -> new TransferSubjects(true, primary, primary, ""));
        assertThatIllegalArgumentException().isThrownBy(() -> new TransferSubjects(true, primary, "", primary));
        assertThatIllegalArgumentException().isThrownBy(() -> new TransferSubjects(true, primary, reader, reader));
    }

    @Test
    void requiresCanonicalIdentifiersAndAnExplicitPrimarySubject() {
        assertThatIllegalArgumentException().isThrownBy(() -> new TransferSubjects(true, "", "", ""));
        assertThatIllegalArgumentException().isThrownBy(() -> new TransferSubjects(true, primary, "name", ""));
        assertThatIllegalArgumentException().isThrownBy(() -> new TransferSubjects(true, primary, "", "1-1-1-1-1"));
    }
}
