"""
Migration: Add Family Circles tables.
Run once: python -m migrations.add_family_circles
"""

import os
import sqlite3

DB_PATH = os.getenv("MT_DATABASE_PATH", "data/magneetar.db")


def migrate():
    conn = sqlite3.connect(DB_PATH)
    db = conn.cursor()

    # ─── Family Circles ──────────────────────────────────────────────────
    db.execute(
        """
        CREATE TABLE IF NOT EXISTS family_circles (
            id TEXT PRIMARY KEY,
            owner_id TEXT NOT NULL,
            name TEXT NOT NULL DEFAULT 'My Family',
            created_at TEXT NOT NULL,
            FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE
        )
    """
    )

    db.execute(
        """
        CREATE TABLE IF NOT EXISTS family_members (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            circle_id TEXT NOT NULL,
            user_id TEXT NOT NULL,
            role TEXT NOT NULL DEFAULT 'member',
            joined_at TEXT NOT NULL,
            FOREIGN KEY (circle_id) REFERENCES family_circles(id) ON DELETE CASCADE,
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
            UNIQUE(circle_id, user_id)
        )
    """
    )

    # ─── Indexes ─────────────────────────────────────────────────────────
    db.execute("CREATE INDEX IF NOT EXISTS idx_family_circles_owner ON family_circles(owner_id)")
    db.execute("CREATE INDEX IF NOT EXISTS idx_family_members_circle ON family_members(circle_id)")
    db.execute("CREATE INDEX IF NOT EXISTS idx_family_members_user ON family_members(user_id)")

    conn.commit()
    conn.close()
    print("Migration complete: family_circles")


if __name__ == "__main__":
    migrate()
