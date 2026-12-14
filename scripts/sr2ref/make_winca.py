"""Write a CA bundle from the Windows ROOT + CA certificate stores (this machine intercepts TLS).
usage: python -I scripts/sr2ref/make_winca.py <out.pem>
then:  SSL_CERT_FILE=<out.pem> python -m yt_dlp --compat-options no-certifi ..."""
import ssl, sys

out = []
for store in ("ROOT", "CA"):
    for cert, enc, _trust in ssl.enum_certificates(store):
        if enc == "x509_asn":
            out.append(ssl.DER_cert_to_PEM_cert(cert))
open(sys.argv[1], "w", encoding="ascii").write("".join(out))
print(sys.argv[1], len(out), "certs")
