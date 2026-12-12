package dev.handsonai.costmeter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Every call that was made, in memory. The file store (LedgerFile) keeps it between runs. */
public final class Ledger {

    private final List<Entry> entries = new ArrayList<>();

    public Ledger() {}

    public Ledger(List<Entry> existing) {
        entries.addAll(existing);
    }

    public void add(Entry entry) {
        entries.add(entry);
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    /** What one tenant has spent on one UTC day. */
    public BigDecimal spentOn(String tenant, LocalDate day) {
        return entries.stream()
                .filter(e -> e.tenant().equals(tenant) && e.at().atZone(ZoneOffset.UTC).toLocalDate().equals(day))
                .map(Entry::cost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
