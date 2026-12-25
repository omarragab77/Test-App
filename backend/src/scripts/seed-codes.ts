// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import 'dotenv/config';
import { Pool } from 'pg';
import { hashActivationCode } from '../common/security.utils';

/**
 * Idempotently seeds the 3 demo activation codes matching the Android app preview using the
 * runtime ACTIVATION_CODE_PEPPER so no peppered hashes are ever hardcoded inside seed.sql.
 */
async function main() {
  const pool = new Pool({ connectionString: process.env.DATABASE_URL });
  const codes = [
    {
      code: 'SND-2026-CHEM',
      planId: '40000000-0000-4000-8000-000000000002',
      label: 'دفعة تجريبية — الكيمياء العضوية',
    },
    {
      code: 'SND-2026-FULL',
      planId: '40000000-0000-4000-8000-000000000003',
      label: 'دفعة تجريبية — الباقة الشاملة',
    },
    {
      code: 'SND-2026-EXT30',
      planId: '40000000-0000-4000-8000-000000000001',
      label: 'دفعة تجريبية — تمديد باقة التفوق',
    },
  ];

  let insertedCount = 0;
  try {
    for (const item of codes) {
      const hash = hashActivationCode(item.code);
      const exists = await pool.query(`SELECT id FROM activation_codes WHERE code_hash = $1 LIMIT 1`, [hash]);
      if (exists.rows.length > 0) {
        continue;
      }
      const batchRes = await pool.query(
        `INSERT INTO activation_code_batches (plan_id, label, quantity)
         VALUES ($1, $2, 1) RETURNING id`,
        [item.planId, item.label],
      );
      const batchId = batchRes.rows[0].id as string;
      await pool.query(
        `INSERT INTO activation_codes (batch_id, code_hash)
         VALUES ($1, $2) ON CONFLICT (code_hash) DO NOTHING`,
        [batchId, hash],
      );
      insertedCount++;
    }
    console.log(`Seeded ${insertedCount} new demo activation code(s) idempotently.`);
  } finally {
    await pool.end();
  }
}

main().catch((err) => {
  console.error('Failed to seed activation codes:', err instanceof Error ? err.message : 'unknown error');
  process.exit(1);
});
