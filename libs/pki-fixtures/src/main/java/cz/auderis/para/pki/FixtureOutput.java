package cz.auderis.para.pki;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.util.Base64;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

record FixtureOutput(ZipOutputStream zip, Set<String> formats) {

    private static final String PASSWORD = "fixture";

    FixtureOutput {
        formats = Set.copyOf(formats);
    }

    void trust(Certificate root) throws IOException, GeneralSecurityException {
        pem("root", root);
        final var entry = new KeyStore.TrustedCertificateEntry(root);
        stores("trust", "root", entry);
    }

    void identity(FixtureProfile profile, FixtureIdentity leaf, Certificate issuer, Certificate root)
            throws IOException, GeneralSecurityException {
        final String name = profile.name();
        if (profile.certificateOnly()) {
            pem(name, leaf.certificate());
            return;
        }
        if (formats.contains("PEM")) {
            pem(name, leaf.certificate());
        }
        final Certificate[] chain = {leaf.certificate(), issuer, root};
        final var entry = new KeyStore.PrivateKeyEntry(leaf.key(), chain);
        stores(name, name, entry);
    }

    private void stores(String name, String alias, KeyStore.Entry entry)
            throws IOException, GeneralSecurityException {
        final byte[] binary = encode("PKCS12", alias, entry);
        write(name + ".p12", binary);
        if (formats.contains("BASE64")) {
            write(name + ".p12.base64", Base64.getEncoder().encode(binary));
        }
        if (formats.contains("JKS")) {
            write(name + ".jks", encode("JKS", alias, entry));
        }
    }

    private static byte[] encode(String type, String alias, KeyStore.Entry entry)
            throws GeneralSecurityException, IOException {
        final KeyStore store = KeyStore.getInstance(type);
        store.load(null, null);
        if (entry instanceof KeyStore.TrustedCertificateEntry trusted) {
            store.setCertificateEntry(alias, trusted.getTrustedCertificate());
        } else {
            final var protection = new KeyStore.PasswordProtection(PASSWORD.toCharArray());
            store.setEntry(alias, entry, protection);
        }
        final var bytes = new ByteArrayOutputStream();
        store.store(bytes, PASSWORD.toCharArray());
        return bytes.toByteArray();
    }

    private void pem(String name, Certificate certificate) throws IOException, GeneralSecurityException {
        final Base64.Encoder encoder = Base64.getMimeEncoder(64, new byte[] {'\n'});
        final String pem = "-----BEGIN CERTIFICATE-----\n" + encoder.encodeToString(certificate.getEncoded())
                + "\n-----END CERTIFICATE-----\n";
        write(name + ".pem", pem.getBytes(StandardCharsets.US_ASCII));
    }

    private void write(String name, byte[] bytes) throws IOException {
        final var entry = new ZipEntry(name);
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }
}
