import 'dotenv/config';
import { Pool } from 'pg';
import { hashActivationCode } from '../common/security.utils';

/**
 * Seeds the 3 demo activation codes matching the Android app preview using the runtime
 * ACTIVATION_CODE_PEPPER so no peppered hashes are ever hardcoded inside seed.sql.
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

  try {
    for (const item of codes) {
      const batchRes = await pool.query(
        `INSERT INTO activation_code_batches (plan_id, label, quantity)
         VALUES ($1, $2, 1) RETURNING id`,
        [item.planId, item.label],
      );
      const batchId = batchRes.rows[0].id as string;
      const hash = hashActivationCode(item.code);
      await pool.query(
        `INSERT INTO activation_codes (batch_id, code_hash)
         VALUES ($1, $2) ON CONFLICT (code_hash) DO NOTHING`,
        [batchId, hash],
      );
    }
    console.log('Seeded demo activation code hashes successfully.');
  } finally {
    await pool.end();
  }
}

main().catch((err) => {
  console.error('Failed to seed activation codes:', err);
  process.exit(1);
});
