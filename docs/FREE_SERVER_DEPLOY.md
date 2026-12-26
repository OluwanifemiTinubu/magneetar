# Free server deploy (Oracle Cloud Always Free)

The workstation docker stack only runs while your PC is on. For an always-on
deploy, use Oracle Cloud Always Free (no charge, credit card only for
verification).

## What you get (free, forever)
- 1 ARM VM: 2 OCPU, 12 GB RAM, 200 GB storage, 10 TB outbound/month.
- Ubuntu 24.04 (aarch64).

## 1. Create the VM
1. Sign up at https://signup.oraclecloud.com (credit card required for
   verification; not charged).
2. Console -> Compute -> Instances -> Create instance.
3. Name: magneetar.
4. Image: Ubuntu 24.04 (Always Free eligible).
5. Shape: Ampere -> VM.Standard.A1.Flex, 2 OCPU, 12 GB.
6. Add your SSH public key.
7. Boot volume: 100 GB (counts toward 200 GB total).
8. Create. Note the public IP.

## 2. Open ports
Oracle blocks 80/443 by default. In the instance VNIC security list, add
ingress rules for TCP 80 and 443 (source 0.0.0.0/0). Also open 22 for SSH.

## 3. Install Docker
SSH in, then:
    sudo apt update && sudo apt install -y docker.io docker-compose-plugin
    sudo usermod -aG docker $USER
    newgrp docker

## 4. Clone and configure
    git clone https://github.com/OluwanifemiTinubu/magneetar.git
    cd magneetar
    cp server/.env.example server/.env
    # Edit server/.env: set MT_DATABASE_URL to postgres, MT_REDIS_URL to redis,
    # MT_JWT_SECRET, MT_ENCRYPTION_KEY, MT_API_KEY, MT_ENVIRONMENT=production.
    # Use strong random values (openssl rand -hex 32).

## 5. Point the domain
In Cloudflare DNS, set A records for magneetar.me, app.magneetar.me and
api.magneetar.me to the VM public IP (proxied, orange cloud).

## 6. Run
    docker compose up -d
    docker compose logs -f

## 7. (Optional) Cloudflare Tunnel instead of direct IP
If you prefer not to expose the VM IP, run cloudflared on the VM with the
config in deploy/cloudflared/config.yml (pointing at the docker service names).

## Notes
- The GitHub Actions deploy to Railway/Cloudflare Pages is optional. With
  this VM, the workstation docker stack is no longer needed.
- Keep the VM under 20% CPU average or Oracle may reclaim it.
- Back up the Postgres volume regularly (pg_dump to object storage).
