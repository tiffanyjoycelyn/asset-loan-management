/** Menampilkan error validasi dari backend langsung di field form yang bersangkutan. */
export function applyFieldErrors(form, error) {
  const entries = Object.entries(error?.fieldErrors || {});
  if (entries.length === 0) return false;
  form.setFields(entries.map(([name, message]) => ({ name, errors: [message] })));
  return true;
}
