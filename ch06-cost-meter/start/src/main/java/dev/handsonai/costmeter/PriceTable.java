package dev.handsonai.costmeter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Prices per model, loaded from prices.json. A model with no price is an error, never a silent zero. */
public final class PriceTable {

    private final Map<String, Price> prices;

    public PriceTable(Map<String, Price> prices) {
        this.prices = Map.copyOf(prices);
    }

    public static PriceTable load(Path file) throws IOException {
        JsonNode models = new ObjectMapper().readTree(Files.readString(file)).path("models");
        Map<String, Price> map = new LinkedHashMap<>();
        models.fields().forEachRemaining(e -> map.put(e.getKey(), new Price(
                new BigDecimal(e.getValue().path("inputPerMillion").asText("0")),
                new BigDecimal(e.getValue().path("outputPerMillion").asText("0")))));
        return new PriceTable(map);
    }

    public Price priceFor(String model) {
        Price price = prices.get(model);
        if (price == null) {
            throw new IllegalArgumentException("No price for model '" + model + "'. Add it to prices.json.");
        }
        return price;
    }
}
