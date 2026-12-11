# MediTrace – ER diagram

Rendered automatically by GitHub (Mermaid). Source of truth: [`sql/schema.sql`](../sql/schema.sql).

```mermaid
erDiagram
    USERS ||--o{ BATCHES : "manufactures"
    BATCHES ||--|{ PACKS : "contains"
    USERS |o--o{ PACKS : "currently holds"
    BATCHES ||--|{ TRANSACTIONS : "history of"
    USERS ||--o{ TRANSACTIONS : "sends (from)"
    USERS |o--o{ TRANSACTIONS : "receives (to)"
    BLOCKS |o--o| TRANSACTIONS : "seals"
    TRANSACTIONS ||--o{ TRANSACTION_PACKS : "carries"
    PACKS ||--o{ TRANSACTION_PACKS : "travels in"
    PACKS |o--o{ SCANS : "is scanned in"
    SCANS |o--o{ REPORTS : "leads to"
    BATCHES ||--o{ RECALLS : "is recalled by"
    USERS ||--o{ RECALLS : "issues"

    USERS {
        BIGINT user_id PK
        VARCHAR username UK
        VARCHAR email UK
        VARCHAR password_hash "PBKDF2-SHA512"
        VARCHAR full_name
        ENUM role "MANUFACTURER|DISTRIBUTOR|PHARMACY"
        VARCHAR company
        VARCHAR city
        VARCHAR license_no
        DATETIME created_at
        VARCHAR public_key "RSA-2048, Base64 X.509"
        VARCHAR private_key_enc "AES-256-GCM, key from password"
    }
    BATCHES {
        BIGINT batch_id PK
        VARCHAR batch_no UK "e.g. B1023"
        VARCHAR medicine_name
        VARCHAR strength
        VARCHAR dosage_form
        BIGINT manufacturer_id FK
        DATE mfg_date
        DATE expiry_date
        DECIMAL mrp "INR"
        INT pack_count
        DATETIME created_at
    }
    PACKS {
        BIGINT pack_id PK
        VARCHAR pack_code UK "MT-B1023-7F3A9C"
        BIGINT batch_id FK
        ENUM status "IN_CHAIN|IN_TRANSIT|SOLD"
        BIGINT current_holder_id FK
        VARCHAR sold_city
        DATETIME sold_at
        DATETIME created_at
    }
    BLOCKS {
        INT block_index PK
        CHAR prev_hash "links to previous block"
        CHAR hash UK "SHA-256"
        BIGINT nonce "proof-of-work"
        BIGINT timestamp "epoch ms"
        TEXT data_json "txHash, batchHash/packsHash, signature, signerKey"
        VARCHAR signature "copy of the sealed RSA signature"
    }
    TRANSACTIONS {
        BIGINT tx_id PK
        BIGINT batch_id FK
        ENUM tx_type "REGISTER|HANDOVER"
        BIGINT from_user_id FK
        BIGINT to_user_id FK
        INT quantity
        DATETIME tx_time
        INT block_index FK, UK "NULL until mined"
        VARCHAR remarks
        DATETIME received_at "HANDOVER: receiver confirmed"
        VARCHAR signature "RSA signature of the acting user"
    }
    TRANSACTION_PACKS {
        BIGINT tx_id PK, FK
        BIGINT pack_id PK, FK
    }
    SCANS {
        BIGINT scan_id PK
        VARCHAR pack_code
        BIGINT pack_id FK
        ENUM result "GENUINE|TAMPERED|POSSIBLE_FAKE|NOT_FOUND"
        VARCHAR city
        VARCHAR ip_address
        VARCHAR user_agent
        DATETIME scanned_at
    }
    REPORTS {
        BIGINT report_id PK
        VARCHAR pack_code
        BIGINT scan_id FK
        VARCHAR reporter_name
        VARCHAR reporter_phone
        VARCHAR city
        VARCHAR description
        ENUM status "OPEN|INVESTIGATING|CLOSED"
        DATETIME created_at
    }
    RECALLS {
        BIGINT recall_id PK
        BIGINT batch_id FK
        BIGINT issued_by FK
        VARCHAR reason
        ENUM severity "CLASS_I|CLASS_II|CLASS_III"
        DATE recall_date
        BOOLEAN active
    }
```

## Design notes

- **One `users` table with a `role` column** rather than three tables. The three roles share the same columns, and the Java side still gets proper subclasses through `UserFactory`.
- **`packs` is one row per physical pack.** That is what makes a copied QR detectable: a second scan of a code whose status is already `SOLD`.
- **`transaction_packs` is a pure link table** (composite primary key). A handover can carry part of a batch, so each pack gets its own journey; the sorted list of codes is sealed in the block as `packsHash`.
- **Only the public key is readable.** `private_key_enc` is useless without the user's password, and the block seals a fingerprint of the public key, so replacing a key is detected.
- **`transactions.block_index` is nullable and UNIQUE.** A row is written immediately, then the Miner thread links it to exactly one block.
- **`scans.pack_code` has no foreign key**, so scans of unknown (fake) codes are recorded too.
- **`blocks.data_json` is `TEXT`, not `JSON`.** MySQL would re-format a JSON column and change the hash.
- **Deletes are restricted** (no `ON DELETE CASCADE` on ledger tables). Supply-chain history must never disappear silently.
