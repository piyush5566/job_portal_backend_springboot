#!/bin/bash

# Secret Scanning Script
# Scans property files for potential plaintext secrets
# Usage: ./scripts/check-secrets.sh

set -e

echo "Scanning for plaintext secrets in property files..."
echo ""

# Patterns to detect potential secrets (excluding environment variable references)
SECRET_PATTERNS=(
  "password\s*=\s*.+"
  "secret\s*=\s*.+"
  "key\s*=\s*.+"
  "token\s*=\s*.+"
  "api[_-]?key\s*=\s*.+"
  "access[_-]?key\s*=\s*.+"
  "private[_-]?key\s*=\s*.+"
)

# Files to scan
PROPERTY_FILES=(
  "src/main/resources/application.properties"
  "src/main/resources/application*.yml"
  "src/main/resources/application*.yaml"
)

FOUND_SECRETS=0

for file in "${PROPERTY_FILES[@]}"; do
  # Handle glob patterns safely - expand glob into array without word splitting on results
  shopt -s nullglob
  # Bash array assignment expands globs and keeps each match as its own element
  expanded_files=($file)
  shopt -u nullglob
  
  # Iterate over expanded files with proper quoting to preserve filenames with spaces
  for actual_file in "${expanded_files[@]}"; do
    if [ -f "$actual_file" ]; then
      echo "Scanning $actual_file..."
      
      for pattern in "${SECRET_PATTERNS[@]}"; do
        # Check for matches, excluding lines with ${} (environment variable references)
        # and excluding commented lines
        MATCHES=$(grep -iE "$pattern" "$actual_file" | grep -v "^\s*#" | grep -v "\${" || true)
        
        if [ -n "$MATCHES" ]; then
          echo "  ❌ Potential plaintext secret detected: $pattern"
          echo "$MATCHES" | sed 's/^/    /'
          FOUND_SECRETS=1
        fi
      done
    fi
  done
done

# Special check for Redis password property (should not exist)
if [ -f "src/main/resources/application.properties" ]; then
  if grep -Eq "spring.data.redis.password\s*=" src/main/resources/application.properties 2>/dev/null; then
    echo "  ❌ Redis password property found in application.properties"
    echo "     Redis password should be set via REDIS_PASSWORD environment variable only."
    FOUND_SECRETS=1
  fi
fi

echo ""
if [ $FOUND_SECRETS -eq 1 ]; then
  echo "❌ Plaintext secrets detected in property files!"
  echo "   Please use environment variables or a secrets manager instead."
  echo "   See README.md for secure configuration guidance."
  exit 1
else
  echo "✓ No plaintext secrets detected in property files."
  exit 0
fi




