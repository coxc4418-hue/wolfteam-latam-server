"""
WolfTeam Private Server - Veritabani Kurulum Scripti
---------------------------------------------------
Kullanim: python import_db.py
Baglanti: root@localhost (sifresiz)
MySQL'in (XAMPP) calistigindan emin ol.
"""

import mysql.connector
import sys
import os

SQL_FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "wolfteam_db.sql")

def main():
    if not os.path.exists(SQL_FILE):
        print(f"[HATA] SQL dosyasi bulunamadi: {SQL_FILE}")
        sys.exit(1)

    try:
        conn = mysql.connector.connect(
            host="localhost",
            user="root",
            password="",
            charset="utf8"
        )
    except mysql.connector.Error as e:
        print(f"[HATA] MySQL baglantisi basarisiz: {e}")
        print("1) XAMPP'in calistigindan emin ol")
        print("2) MySQL servisinin acik oldugunu kontrol et")
        sys.exit(1)

    cursor = conn.cursor()
    print("[OK] MySQL'e baglanildi (root@sifresiz)")

    with open(SQL_FILE, "r", encoding="utf-8") as f:
        sql = f.read()

    statements = []
    current = ""
    for line in sql.split("\n"):
        stripped = line.strip()
        if stripped.startswith("--") or stripped.startswith("#") or stripped == "":
            continue
        current += " " + line
        if stripped.rstrip().endswith(";"):
            statements.append(current.strip())
            current = ""

    success = 0
    failed = 0
    for stmt in statements:
        try:
            cursor.execute(stmt)
            success += 1
        except mysql.connector.Error as e:
            failed += 1
            print(f"  [UYARI] {e}")

    conn.commit()
    cursor.close()
    conn.close()

    print(f"\n[OK] Islem tamam! Basarili: {success}, Hata: {failed}")
    print("\nKullanici bilgileri:")
    print("  Kullanici: admin")
    print("  Sifre:     admin")
    print("  DB adi:    wolfteam")

if __name__ == "__main__":
    main()
