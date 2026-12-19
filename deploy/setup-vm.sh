#!/usr/bin/env bash
# Roda UMA vez na VM Ubuntu (aarch64) como ubuntu: bash setup-vm.sh
set -euo pipefail

# Docker + compose plugin
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker "$USER"

# Swap 4G (rede de segurança contra OOM na subida simultânea das JVMs)
if ! swapon --show | grep -q /swapfile; then
  sudo fallocate -l 4G /swapfile && sudo chmod 600 /swapfile
  sudo mkswap /swapfile && sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
fi

# Ubuntu da OCI vem com iptables REJECT: abre 80/443 antes da regra de rejeição.
sudo iptables -I INPUT 6 -p tcp --dport 80 -j ACCEPT
sudo iptables -I INPUT 6 -p tcp --dport 443 -j ACCEPT
sudo apt-get install -y iptables-persistent && sudo netfilter-persistent save

mkdir -p ~/erp/deploy/{nginx/conf.d,www/web,www/admin,certbot/conf,certbot/www}
echo "OK. Saia e entre de novo no SSH pro grupo docker valer."
