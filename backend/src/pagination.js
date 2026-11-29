import mongoose from 'mongoose';

export function pageQuery(query, dateField, extra = []) {
  if (Object.keys(query).some(key => !['cursor', 'limit', ...extra].includes(key))) return null;
  const { cursor, limit = '20' } = query;
  if (typeof limit !== 'string' || !/^(?:[1-9]|[1-4]\d|50)$/.test(limit)) return null;
  const sort = { [dateField]: -1, _id: -1 };
  const page = { limit: Number(limit), filter: {}, sort };
  if (cursor === undefined) return page;
  if (typeof cursor !== 'string' || !/^[A-Za-z0-9_-]{66}$/.test(cursor)) return null;
  const decoded = Buffer.from(cursor, 'base64url');
  if (decoded.toString('base64url') !== cursor) return null;
  const [timestamp, hex] = decoded.toString('utf8').split('|');
  const date = new Date(timestamp);
  if (!/^[\da-f]{24}$/.test(hex ?? '') || !Number.isFinite(date.valueOf()) || date.toISOString() !== timestamp) return null;
  const id = new mongoose.Types.ObjectId(hex);
  page.filter = { $or: [{ [dateField]: { $lt: date } }, { [dateField]: date, _id: { $lt: id } }] };
  return page;
}

export function pageResult(rows, limit, dateField, serialize) {
  const items = rows.slice(0, limit);
  const last = items.at(-1);
  return {
    items: items.map(serialize),
    nextCursor: rows.length > limit
      ? Buffer.from(last[dateField].toISOString() + '|' + last.id).toString('base64url')
      : null,
  };
}
