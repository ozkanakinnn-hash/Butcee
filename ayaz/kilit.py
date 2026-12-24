#!/usr/bin/env python3
"""Ayaz'ın kaynak paketini herkese açık depoda şifreli taşır (X25519 + HKDF + ChaCha20-Poly1305).
Özel anahtar hiçbir yere yazılmaz: iş akışında ASC_PRIVATE_KEY sırrından tek yönlü türetilir. Burada yalnız açık anahtar durur.
  kilit.py acik                        açık anahtarı yazar (iş akışında)
  kilit.py kilitle <girdi> <çıktı>     acik-anahtar.txt ile şifreler (her yerde)
  kilit.py ac <girdi> <çıktı>          çözer (iş akışında)"""
import base64, os, pathlib, re, sys
from cryptography.hazmat.primitives import hashes, serialization as ser
from cryptography.hazmat.primitives.asymmetric.x25519 import X25519PrivateKey, X25519PublicKey
from cryptography.hazmat.primitives.ciphers.aead import ChaCha20Poly1305
from cryptography.hazmat.primitives.kdf.hkdf import HKDF

ACIK = pathlib.Path(__file__).with_name("acik-anahtar.txt")
turet = lambda gizli, tuz, ad: HKDF(hashes.SHA256(), 32, tuz, ad).derive(gizli)
ham = lambda k: k.public_bytes(ser.Encoding.Raw, ser.PublicFormat.Raw)

def ozel():
    g = re.sub(r"-----(BEGIN|END)[A-Z ]*-----", "", os.environ["ASC_PRIVATE_KEY"]); g = re.sub(r"[^A-Za-z0-9+/=]", "", g)
    if len(g) < 100: sys.exit("ASC_PRIVATE_KEY yok ya da çok kısa")
    return X25519PrivateKey.from_private_bytes(turet(g.encode(), b"ayaz-paket", b"x25519 v1"))

is_ = sys.argv[1]
if is_ == "acik": print("ACIK_ANAHTAR", base64.b64encode(ham(ozel().public_key())).decode())
elif is_ == "kilitle":
    alici = X25519PublicKey.from_public_bytes(base64.b64decode(ACIK.read_text())); e = X25519PrivateKey.generate(); ep = ham(e.public_key())
    veri = ChaCha20Poly1305(turet(e.exchange(alici), ep + ham(alici), b"paket v1")).encrypt(b"\0" * 12, open(sys.argv[2], "rb").read(), ep)
    open(sys.argv[3], "wb").write(ep + veri)
elif is_ == "ac":
    d = open(sys.argv[2], "rb").read(); ep, o = d[:32], ozel()
    open(sys.argv[3], "wb").write(ChaCha20Poly1305(turet(o.exchange(X25519PublicKey.from_public_bytes(ep)), ep + ham(o.public_key()), b"paket v1")).decrypt(b"\0" * 12, d[32:], ep))
