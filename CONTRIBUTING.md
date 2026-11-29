# Berkontribusi ke Lily Station / Contributing

Terima kasih telah tertarik berkontribusi pada **Lily Station**.

## Alur Kerja / Workflow

1. Fork repositori ini dan buat branch baru dari `main` (`feat/<topik>` atau `fix/<topik>`).
2. Pastikan perubahan tetap mengikuti kontrak desain di [AGENTS.md](AGENTS.md):
   - UI **Icon-First** dan minimal teks.
   - Tidak ada path hardcoded atau kredensial/data pribadi.
   - Tambahkan/perbarui unit test di `:core:model` untuk perubahan logika klasifikasi atau scanner.
3. Gunakan format **Conventional Commits**:
   - `feat: ...` untuk fitur baru
   - `fix: ...` untuk perbaikan bug
   - `docs: ...` untuk dokumentasi
   - `test: ...` untuk penambahan pengujian
   - `ci: ...` untuk perubahan workflow GitHub Actions
4. Ajukan Pull Request melalui template yang tersedia dan pastikan seluruh cek **Android CI** hijau (`:core:model:test`, `lintDebug`, `assembleDebug`).
