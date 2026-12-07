export function activeClaim(claim) {
  return { ...claim, leaseUntil: { $gt: new Date() } };
}

export function finishOperation(Operation, claim, fields) {
  return Operation.updateOne(claim, { $set: fields, $unset: { leaseUntil: 1, leaseToken: 1 } });
}

export async function createOnce(Operation, selector, fields) {
  try {
    return await Operation.create({ ...selector, ...fields });
  } catch (error) {
    if (error.code !== 11000) throw error;
    const saved = await Operation.findOne(selector);
    if (!saved) throw error;
    return saved;
  }
}
