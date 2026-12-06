import mongoose from 'mongoose';
import { createStoryModels } from '../src/story-models.js';
import { summarizeUsage, usageMarkdown, usageProjection, usageReportOptions } from '../src/usage-report.js';

async function main() {
  const { filter, json } = usageReportOptions(process.argv.slice(2));
  const uri = process.env.MONGODB_URI;
  if (!uri) throw new Error('Set MONGODB_URI before running usage:report.');
  const connection = mongoose.createConnection(uri, {
    autoCreate: false, autoIndex: false, serverSelectionTimeoutMS: 5000,
  });
  try {
    const { AiUsage } = createStoryModels(await connection.asPromise());
    const records = AiUsage.find(filter).select(usageProjection).lean().cursor();
    const rows = await summarizeUsage(records);
    console.log(json ? JSON.stringify(rows, null, 2) : usageMarkdown(rows));
  } catch (error) {
    // Connection errors may include details from the MongoDB URI.
    throw new Error(`Cannot read MongoDB usage (${error.name}). Check MONGODB_URI and database read access.`);
  } finally {
    await connection.close();
  }
}

main().catch(error => {
  console.error(error.message);
  process.exitCode = 1;
});
