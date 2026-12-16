import dayjs from 'dayjs';

export const DATE_FORMAT = 'DD MMM YYYY';
export const API_DATE_FORMAT = 'YYYY-MM-DD';

export const formatDate = (value) => (value ? dayjs(value).format(DATE_FORMAT) : '-');

export const formatDateTime = (value) => (value ? dayjs(value).format('DD MMM YYYY, HH:mm') : '-');

export const formatRange = (start, end) => `${formatDate(start)} – ${formatDate(end)}`;

/**
 * Mencari jadwal yang bentrok dengan [start, end]. Peminjaman yang terlambat dikembalikan
 * dianggap masih berlangsung (sama seperti aturan di backend).
 */
export function findClash(bookedRanges, start, end) {
  const s = dayjs(start).startOf('day');
  const e = dayjs(end).startOf('day');
  return (bookedRanges || []).find((range) => {
    const rangeStart = dayjs(range.startDate);
    const rangeEnd = dayjs(range.endDate);
    const startsBeforeRequestEnds = !rangeStart.isAfter(e, 'day');
    return startsBeforeRequestEnds && (range.overdue || !rangeEnd.isBefore(s, 'day'));
  });
}
