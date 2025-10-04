import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;

public class DataStore {
    private final ConcurrentSkipListMap<String, String> map;
    private final ConcurrentHashMap<String, Long> expiryMap;

    public DataStore() {
        expiryMap = new ConcurrentHashMap<>();
        map = new ConcurrentSkipListMap<>((k1, k2) -> {
            synchronized (expiryMap) {
                return Long.compare(expiryMap.getOrDefault(k1, Long.MAX_VALUE),
                                    expiryMap.getOrDefault(k2, Long.MAX_VALUE));
            }
        });
    }

    private void handleExpiry() {
        while (true) {
            final var entry = map.firstEntry();
            if (entry == null) {
                break;
            }
            final Long expiry = expiryMap.get(entry.getKey());
            if (expiry == null || System.currentTimeMillis() < expiry) {
                break;
            }
            System.out.println("removing " + entry.getKey());
            map.remove(entry.getKey());
        }
    }

    public String get(String key) {
        handleExpiry();
        return map.get(key);
    }

    public void put(String key, String value, Optional<Duration> expiry) {
        if (expiry.isPresent()) {
            expiryMap.put(key, System.currentTimeMillis() + expiry.get().toMillis());
        }
        map.put(key, value);
    }
}
