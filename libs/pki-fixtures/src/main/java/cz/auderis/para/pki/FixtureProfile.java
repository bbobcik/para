package cz.auderis.para.pki;

import org.bouncycastle.util.IPAddress;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

record FixtureProfile(String name, String purpose, List<String> hosts, String validity, boolean certificateOnly,
                      FixtureAlgorithm algorithm) {

    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9-]{0,61}[a-z0-9]|[a-z]");

    FixtureProfile {
        hosts = List.copyOf(hosts);
    }

    static FixtureProfile authority(String name, FixtureAlgorithm algorithm) {
        return new FixtureProfile(name, "authority", List.of(), "normal", false, algorithm);
    }

    static FixtureProfile parse(Object entry, boolean explicitAlgorithm, FixtureAlgorithm algorithm) {
        if (entry instanceof String label) {
            validateName(label);
            return new FixtureProfile(label, "generic", List.of(label), "normal", false, algorithm);
        }
        if (!explicitAlgorithm || !(entry instanceof Map<?, ?> map)
                || !Set.of("name", "purpose", "hosts", "validity", "certificateOnly", "rsaBits").containsAll(map.keySet())
                || !(map.get("name") instanceof String label)
                || !(map.get("purpose") instanceof String role)
                || !Set.of("client", "server", "signing").contains(role)) {
            throw new IllegalArgumentException("Expected explicit algorithm, identity name and client, server or signing purpose");
        }
        validateName(label);
        final Object period = map.containsKey("validity") ? map.get("validity") : "normal";
        if (!(period instanceof String dates) || !Set.of("normal", "expired", "future").contains(dates)) {
            throw new IllegalArgumentException("Invalid fixture validity");
        }
        final boolean server = role.equals("server");
        final List<String> names;
        if (map.containsKey("hosts")) {
            if (!server || !(map.get("hosts") instanceof List<?> values) || values.isEmpty()) {
                throw new IllegalArgumentException("Only a server accepts a nonempty hosts list");
            }
            names = values.stream().map(FixtureProfile::host).toList();
        } else {
            names = server ? List.of(label) : List.of();
        }
        final Object selection = map.containsKey("certificateOnly") ? map.get("certificateOnly") : false;
        if (!(selection instanceof Boolean certificateOnly)) {
            throw new IllegalArgumentException("Expected a boolean certificateOnly flag");
        }
        final FixtureAlgorithm keys = algorithm.withSize(map);
        return new FixtureProfile(label, role, names, dates, certificateOnly, keys);
    }

    private static void validateName(String label) {
        if (!NAME.matcher(label).matches() || Set.of("trust", "root", "intermediate").contains(label)) {
            throw new IllegalArgumentException("Expected lowercase DNS labels excluding root, intermediate and trust");
        }
    }

    private static String host(Object value) {
        if (value instanceof String host && host.length() <= 253 && (IPAddress.isValid(host)
                || java.util.Arrays.stream(host.split("\\.", -1))
                        .allMatch(label -> NAME.matcher(label).matches()))) {
            return host;
        }
        throw new IllegalArgumentException("Invalid server DNS name or IP address");
    }
}
