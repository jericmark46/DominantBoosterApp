/**
 * Dominant Booster - Google Drive upload bridge
 *
 * Google Drive share links are read-only, so an Android app cannot upload into a
 * folder anonymously. This small Apps Script runs as YOU (the folder owner) and
 * gives the app a write endpoint.
 *
 * One-time setup:
 *  1. Open https://script.google.com -> New project.
 *  2. Replace Code.gs with this file. Keep FOLDER_ID below.
 *  3. (Optional) set TOKEN to a long random string. Then add "&token=YOUR_TOKEN"
 *     to the /exec URL you paste into the app.
 *  4. Deploy -> New deployment -> Web app.
 *       Execute as: Me
 *       Who has access: Anyone
 *  5. Copy the /exec URL (not the /dev URL) into
 *     Dominant Booster -> Run report -> Apps Script upload URL.
 *
 * The app POSTs the report as text/plain and appends ?name=<file.txt>.
 */

var FOLDER_ID = '1XQHoH2zgjzBw5XvNaVfraAxOtjn4Njox';
var TOKEN = ''; // optional shared secret

function doPost(e) {
  try {
    if (!e || !e.postData || !e.postData.contents) {
      throw new Error('No report body received');
    }
    if (TOKEN && e.parameter.token !== TOKEN) {
      throw new Error('Invalid token');
    }

    var rawName = e.parameter.name || 'dominant-booster-report.txt';
    var name = String(rawName).replace(/[^\w.\-]/g, '_').slice(0, 120);
    if (!/\.txt$/i.test(name)) name += '.txt';

    var folder = DriveApp.getFolderById(FOLDER_ID);
    var blob = Utilities.newBlob(e.postData.contents, 'text/plain', name);
    var file = folder.createFile(blob);

    return ContentService
      .createTextOutput(JSON.stringify({ ok: true, id: file.getId(), name: file.getName() }))
      .setMimeType(ContentService.MimeType.JSON);
  } catch (err) {
    return ContentService
      .createTextOutput(JSON.stringify({ ok: false, error: String(err) }))
      .setMimeType(ContentService.MimeType.JSON);
  }
}

function doGet() {
  return ContentService
    .createTextOutput('Dominant Booster upload bridge is running.')
    .setMimeType(ContentService.MimeType.TEXT);
}
