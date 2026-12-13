# Play Developer API yardımcıları (servis hesabı JSON ile). Anahtar ASLA depoya girmez: scratchpad'a kopyala, işten sonra sil.
# Kullanım: from play_api import token, API, UP  → edits.insert → bundles.upload → tracks.update → edits.validate/commit
import json,time,base64,sys,requests
from cryptography.hazmat.primitives import hashes,serialization
from cryptography.hazmat.primitives.asymmetric import padding
PKG="akin.ai2"; API=f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{PKG}"
UP=f"https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/{PKG}"
def token(path):
    sa=json.load(open(path)); now=int(time.time())
    b=lambda d: base64.urlsafe_b64encode(json.dumps(d).encode()).rstrip(b'=')
    h=b({"alg":"RS256","typ":"JWT"}); c=b({"iss":sa["client_email"],"scope":"https://www.googleapis.com/auth/androidpublisher","aud":sa["token_uri"],"iat":now,"exp":now+3600})
    k=serialization.load_pem_private_key(sa["private_key"].encode(),None)
    sig=base64.urlsafe_b64encode(k.sign(h+b'.'+c,padding.PKCS1v15(),hashes.SHA256())).rstrip(b'=')
    r=requests.post(sa["token_uri"],data={"grant_type":"urn:ietf:params:oauth:grant-type:jwt-bearer","assertion":(h+b'.'+c+b'.'+sig).decode()})
    r.raise_for_status(); return r.json()["access_token"]
