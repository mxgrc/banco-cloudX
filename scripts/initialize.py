from pathlib import Path
import secrets
root=Path(__file__).resolve().parents[1]
path=root/'.env'
if path.exists():
 print('.env ya existe; se conserva sin cambios.')
else:
 keys=['DB_PASSWORD','RABBITMQ_PASSWORD','RABBITMQ_COOKIE','KC_ADMIN_PASSWORD','DEMO_ADMIN_PASSWORD','DEMO_CLIENT_PASSWORD']
 with path.open('x') as f:
  for key in keys: f.write(f'{key}={secrets.token_hex(18)}\n')
 path.chmod(0o600)
 print('Configuración creada. Consulta .env localmente para las claves de acceso.')
