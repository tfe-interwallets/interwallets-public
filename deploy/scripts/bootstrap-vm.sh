#!/usr/bin/env bash
# One-time preparation of an Ubuntu 24.04 VM: Docker, firewall, automatic
# security updates, fail2ban and swap. Run with sudo as the deploy user:
#   sudo DEPLOY_USER="$USER" bash bootstrap-vm.sh
set -euo pipefail

deploy_user="${DEPLOY_USER:?set DEPLOY_USER to the account that will run the stack}"

export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get upgrade -y
apt-get install -y ca-certificates curl ufw fail2ban unattended-upgrades

# Docker Engine and the Compose plugin from Docker's repository.
if ! command -v docker >/dev/null; then
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
  chmod a+r /etc/apt/keyrings/docker.asc
  # shellcheck disable=SC1091
  . /etc/os-release
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu ${VERSION_CODENAME} stable" \
    >/etc/apt/sources.list.d/docker.list
  apt-get update
  apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi
usermod -aG docker "$deploy_user"

# Firewall: SSH and the HTTPS edge only. Compose publishes nothing else, which
# matters because ports published by Docker bypass ufw rules.
ufw default deny incoming
ufw default allow outgoing
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 443/udp
ufw --force enable

systemctl enable --now fail2ban
dpkg-reconfigure -f noninteractive unattended-upgrades

# Swap absorbs JVM start-up peaks on 8 GB machines.
if [[ -z "$(swapon --show --noheadings)" ]]; then
  fallocate -l 4G /swapfile
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >>/etc/fstab
fi

install -d -o "$deploy_user" -g "$deploy_user" "/home/$deploy_user/interwallets"
echo "Done. Log out and back in so $deploy_user can use docker without sudo."
