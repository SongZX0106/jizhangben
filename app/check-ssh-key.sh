#!/bin/bash

# 列出 ~/.ssh 目录下的所有密钥文件，方便确认本机有哪些公钥
ls ~/.ssh/

# 输出 RSA 公钥内容，供添加到 GitHub SSH keys
cat ~/.ssh/id_rsa.pub

# 如果 id_rsa.pub 不存在，再尝试输出 ed25519 公钥
if [ ! -f ~/.ssh/id_rsa.pub ]; then
  cat ~/.ssh/id_ed25519.pub
fi
