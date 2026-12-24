"""Sırdaki API anahtarını düzgün PEM olarak yazar (telefondan yapıştırılan anahtar tek satıra düşebiliyor)."""
import os, re, sys, textwrap
b = re.sub(r"[^A-Za-z0-9+/=]", "", re.sub(r"-----(BEGIN|END)[A-Z ]*-----", "", os.environ["ASC_PRIVATE_KEY"]))
os.umask(0o077); open(sys.argv[1], "w").write("-----BEGIN PRIVATE KEY-----\n" + "\n".join(textwrap.wrap(b, 64)) + "\n-----END PRIVATE KEY-----\n")
