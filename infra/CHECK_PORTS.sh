#!/usr/bin/env bash
echo "Comprobando puertos WolfTeam..."
for p in 80 8080 8444 40706 40707 3306; do
    if ss -tuln | grep -q ":$p "; then
        echo -e "Puerto TCP $p: \e[33mOCUPADO\e[0m"
    else
        echo -e "Puerto TCP $p: \e[32mLIBRE\e[0m"
    fi
done

for u in 40707 40708 40709; do
    if ss -uln | grep -q ":$u "; then
        echo -e "Puerto UDP $u: \e[33mOCUPADO\e[0m"
    else
        echo -e "Puerto UDP $u: \e[32mLIBRE\e[0m"
    fi
done
