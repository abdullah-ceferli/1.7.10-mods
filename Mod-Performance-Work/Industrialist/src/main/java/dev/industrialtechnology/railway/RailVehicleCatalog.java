package dev.industrialtechnology.railway;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Server and client use the same pinned asset index without loading any upstream code. */
public final class RailVehicleCatalog {
    private static final String RESOURCE = "/assets/industrialtech/models/railway/upstream/fleet.json";
    private static final String[] LEGACY_MODELS = {
            "a5_switcher", "ge_40_ton_boxcab", "ge_b40_8w", "emd_sd40-2", "usra_boxcar_classrr40", "p70coach1"
    };
    private static final Map<String, Spec> MODELS = read();
    private static final double[][] EMPTY_SEATS = new double[0][];
    private static final Map<String, double[][]> SEATS = readSeats();

    private RailVehicleCatalog() {}

    public static Iterable<Spec> all() {
        return MODELS.values();
    }

    public static Spec get(String id) {
        return MODELS.get(id);
    }

    public static Spec forSave(StockType oldType, String id) {
        Spec known = get(id);
        return known == null ? get(LEGACY_MODELS[oldType.ordinal()]) : known;
    }

    private static Map<String, double[][]> readSeats() {
        InputStream data = RailVehicleCatalog.class.getResourceAsStream(RESOURCE.replace("fleet.json", "passenger_seats.json"));
        if (data == null) throw new IllegalStateException("Railway passenger seat index is missing");
        try (Reader reader = new InputStreamReader(data, StandardCharsets.UTF_8)) {
            Map<String, double[][]> layouts = new Gson().fromJson(reader, new TypeToken<Map<String, double[][]>>() {}.getType());
            for (Map.Entry<String, double[][]> entry : layouts.entrySet()) {
                Spec spec = MODELS.get(entry.getKey());
                if (spec == null || spec.behavior() != StockType.PASSENGER || entry.getValue().length > 64) {
                    throw new IllegalArgumentException("Invalid passenger layout " + entry.getKey());
                }
                for (double[] seat : entry.getValue()) {
                    if (seat.length != 4 || !Double.isFinite(seat[0]) || !Double.isFinite(seat[1])
                            || !Double.isFinite(seat[2]) || Math.abs(seat[0]) > spec.width / 2
                            || seat[1] < 0 || seat[1] >= spec.height || Math.abs(seat[2]) >= spec.length / 2
                            || seat[3] != 0 && seat[3] != 180) {
                        throw new IllegalArgumentException("Invalid passenger chair " + entry.getKey());
                    }
                }
            }
            return layouts;
        } catch (Exception invalid) {
            throw new IllegalStateException("Cannot read railway seat index", invalid);
        }
    }

    private static Map<String, Spec> read() {
        InputStream data = RailVehicleCatalog.class.getResourceAsStream(RESOURCE);
        if (data == null) throw new IllegalStateException("Railway fleet index is missing");
        try (Reader reader = new InputStreamReader(data, StandardCharsets.UTF_8)) {
            Map<String, Spec> entries = new LinkedHashMap<>();
            for (Spec spec : new Gson().fromJson(reader, Spec[].class)) {
                if (!spec.id.matches("[a-z0-9_-]+") || spec.title.isEmpty()
                        || !(spec.length >= 2 && spec.length <= 48) || !(spec.width > 0 && spec.width <= 8)
                        || !(spec.height > 0 && spec.height <= 12) || spec.mass <= 0 || spec.speed <= 0
                        || entries.put(spec.id, spec) != null) {
                    throw new IllegalArgumentException("Invalid railway vehicle " + spec.id);
                }
            }
            for (String replacement : LEGACY_MODELS) {
                if (!entries.containsKey(replacement)) throw new IllegalArgumentException("Missing legacy replacement " + replacement);
            }
            return Collections.unmodifiableMap(entries);
        } catch (Exception invalid) {
            throw new IllegalStateException("Cannot read railway fleet index", invalid);
        }
    }

    public static final class Spec {
        public String id, title, kind;
        public boolean steam;
        public double length, width, height, mass, traction, speed, cab, seatY, bogie;
        public double smokeZ, smokeY;
        public Map<String,String> liveries = Collections.emptyMap();

        double[][] seats() { return SEATS.getOrDefault(id, EMPTY_SEATS); }

        public int seatCount() { return seats().length; }

        public boolean handCar() {
            return "hand_car".equals(kind);
        }

        public StockType behavior() {
            switch (kind) {
                case "locomotives":
                    return steam ? StockType.STEAM : StockType.INDUSTRIAL;
                case "hand_car":
                    return StockType.INDUSTRIAL;
                case "passenger":
                    return "b70baggage".equals(id) ? StockType.FREIGHT : StockType.PASSENGER;
                default:
                    return StockType.FREIGHT;
            }
        }
    }
}
