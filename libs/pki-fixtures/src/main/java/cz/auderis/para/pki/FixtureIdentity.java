package cz.auderis.para.pki;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.util.IPAddress;

import java.io.IOException;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.Date;

record FixtureIdentity(PrivateKey key, X509Certificate certificate) {

    static FixtureIdentity root(FixtureRecipe recipe) throws GeneralSecurityException, IOException, OperatorCreationException {
        final KeyPair pair = recipe.algorithm().key(recipe.seed(), "root");
        final var subject = new X500Name("CN=Para Test Root");
        final FixtureProfile root = FixtureProfile.authority("root", recipe.algorithm());
        return issue(subject, pair, subject, pair.getPrivate(), 1, root);
    }

    FixtureIdentity child(FixtureRecipe recipe, FixtureProfile profile, int serial)
            throws GeneralSecurityException, IOException, OperatorCreationException {
        final KeyPair pair = profile.algorithm().key(recipe.seed(), profile.name());
        final var subject = new X500Name("CN=" + profile.name());
        final X500Name issuer = X500Name.getInstance(certificate.getSubjectX500Principal().getEncoded());
        return issue(subject, pair, issuer, key, serial, profile);
    }

    private static FixtureIdentity issue(X500Name subject, KeyPair pair, X500Name issuer,
                                         PrivateKey signer, int serial, FixtureProfile profile)
            throws GeneralSecurityException, IOException, OperatorCreationException {
        final String from = profile.validity().equals("future") ? "2044-01-01" : "2025-01-01";
        final String until = profile.validity().equals("expired") ? "2025-01-02" : "2045-01-01";
        final Date start = Date.from(Instant.parse(from + "T00:00:00Z"));
        final Date end = Date.from(Instant.parse(until + "T00:00:00Z"));
        final var builder = new JcaX509v3CertificateBuilder(issuer, BigInteger.valueOf(serial),
                start, end, subject, pair.getPublic());
        final boolean authority = profile.purpose().equals("authority");
        final var constraints = new BasicConstraints(authority);
        final var usage = new KeyUsage(authority ? KeyUsage.keyCertSign | KeyUsage.cRLSign : KeyUsage.digitalSignature);
        builder.addExtension(Extension.basicConstraints, true, constraints);
        builder.addExtension(Extension.keyUsage, true, usage);
        if (!profile.hosts().isEmpty()) {
            final GeneralName[] hosts = profile.hosts().stream()
                    .map(FixtureIdentity::alternativeName)
                    .toArray(GeneralName[]::new);
            final var names = new GeneralNames(hosts);
            builder.addExtension(Extension.subjectAlternativeName, false, names);
        }
        if (profile.purpose().equals("client") || profile.purpose().equals("server")) {
            final KeyPurposeId purpose = profile.purpose().equals("client")
                    ? KeyPurposeId.id_kp_clientAuth : KeyPurposeId.id_kp_serverAuth;
            final var extended = new ExtendedKeyUsage(purpose);
            builder.addExtension(Extension.extendedKeyUsage, false, extended);
        }
        final var signerBuilder = new JcaContentSignerBuilder(profile.algorithm().signature());
        final ContentSigner signature = signerBuilder.build(signer);
        final var converter = new JcaX509CertificateConverter();
        final X509Certificate cert = converter.getCertificate(builder.build(signature));
        return new FixtureIdentity(pair.getPrivate(), cert);
    }

    private static GeneralName alternativeName(String host) {
        final int type = IPAddress.isValid(host) ? GeneralName.iPAddress : GeneralName.dNSName;
        return new GeneralName(type, host);
    }
}
