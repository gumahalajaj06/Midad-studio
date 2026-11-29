import http from 'node:http';

/**
 * Midad Studio Secure Music Generation Proxy
 * Keeps ELEVENLABS_API_KEY and STABILITY_API_KEY strictly server-side.
 *
 * Endpoints:
 *   GET  /api/music/capabilities?provider=ELEVENLABS_MUSIC|STABILITY_AUDIO
 *   POST /api/music/generate
 *   POST /api/music/edit (multipart/form-data forwarding audio + prompt)
 */

const PORT = Number(process.env.PORT || 8080);
const ELEVENLABS_API_KEY = process.env.ELEVENLABS_API_KEY || '';
const STABILITY_API_KEY = process.env.STABILITY_API_KEY || '';

function sendJson(res, status, data) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' });
  res.end(JSON.stringify(data));
}

async function readJsonBody(req) {
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  return JSON.parse(Buffer.concat(chunks).toString('utf-8') || '{}');
}

async function readRawBody(req) {
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  return Buffer.concat(chunks);
}

async function handleGenerate(req, res) {
  const body = await readJsonBody(req);
  const provider = body.provider || 'ELEVENLABS_MUSIC';

  if (provider === 'ELEVENLABS_MUSIC') {
    if (!ELEVENLABS_API_KEY) {
      return sendJson(res, 503, { error: 'ELEVENLABS_API_KEY is not configured on backend.' });
    }
    const outputFormat = body.elevenLabsOutputFormat || 'mp3_44100_128';
    const upstream = await fetch(`https://api.elevenlabs.io/v1/music?output_format=${encodeURIComponent(outputFormat)}`, {
      method: 'POST',
      headers: {
        'xi-api-key': ELEVENLABS_API_KEY,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        model_id: body.modelId || 'music_v2_5',
        prompt: body.prompt,
        music_length_ms: Number(body.musicLengthMs || 30000),
        force_instrumental: Boolean(body.instrumentalOnly),
        seed: body.seed ? Number(body.seed) : undefined
      })
    });

    if (!upstream.ok) {
      const err = await upstream.text();
      return sendJson(res, upstream.status, { error: err });
    }

    const arrayBuf = await upstream.arrayBuffer();
    res.writeHead(200, {
      'Content-Type': upstream.headers.get('content-type') || 'audio/mpeg',
      'X-License-Summary': 'ElevenLabs Music - subject to configured plan license'
    });
    res.end(Buffer.from(arrayBuf));
    return;
  }

  if (provider === 'STABILITY_AUDIO') {
    if (!STABILITY_API_KEY) {
      return sendJson(res, 503, { error: 'STABILITY_API_KEY is not configured on backend.' });
    }
    const form = new FormData();
    form.append('prompt', body.prompt || '');
    form.append('duration', String(Number(body.durationSec || 30)));
    form.append('output_format', (body.outputFormat || 'mp3').toLowerCase() === 'wav' ? 'wav' : 'mp3');
    if (body.seed) form.append('seed', String(body.seed));

    const upstream = await fetch('https://api.stability.ai/v2beta/audio/stable-audio-2/text-to-audio', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${STABILITY_API_KEY}`,
        Accept: 'audio/*'
      },
      body: form
    });

    if (!upstream.ok) {
      const err = await upstream.text();
      return sendJson(res, upstream.status, { error: err });
    }

    const arrayBuf = await upstream.arrayBuffer();
    res.writeHead(200, {
      'Content-Type': upstream.headers.get('content-type') || 'audio/mpeg',
      'X-License-Summary': 'Stability AI Stable Audio 2 - subject to Stability license tier'
    });
    res.end(Buffer.from(arrayBuf));
    return;
  }

  return sendJson(res, 400, { error: `Unsupported provider: ${provider}` });
}

async function handleEdit(req, res) {
  const contentType = req.headers['content-type'] || '';
  const rawBody = await readRawBody(req);
  if (!STABILITY_API_KEY) {
    return sendJson(res, 503, { error: 'STABILITY_API_KEY is required for audio-to-audio / inpaint editing.' });
  }
  const parsedReq = new Request('http://localhost/edit', {
    method: 'POST',
    headers: { 'content-type': contentType },
    body: rawBody
  });
  const form = await parsedReq.formData();
  const op = String(form.get('operation') || 'remix');
  const upstreamPath = op === 'inpaint'
    ? 'https://api.stability.ai/v2beta/audio/stable-audio-2/inpaint'
    : 'https://api.stability.ai/v2beta/audio/stable-audio-2/audio-to-audio';

  const forward = new FormData();
  forward.append('prompt', String(form.get('prompt') || ''));
  forward.append('duration', String(form.get('durationSec') || '30'));
  forward.append('output_format', String(form.get('outputFormat') || 'mp3').toLowerCase() === 'wav' ? 'wav' : 'mp3');
  if (op === 'inpaint') {
    forward.append('mask_start', String(form.get('maskStartSec') || '0'));
    forward.append('mask_end', String(form.get('maskEndSec') || '5'));
  } else {
    forward.append('strength', String(form.get('strength') || '0.55'));
  }
  const audioFile = form.get('audio');
  if (audioFile) forward.append('audio', audioFile);

  const upstream = await fetch(upstreamPath, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${STABILITY_API_KEY}`,
      Accept: 'audio/*'
    },
    body: forward
  });

  if (!upstream.ok) {
    const err = await upstream.text();
    return sendJson(res, upstream.status, { error: err });
  }
  const arrayBuf = await upstream.arrayBuffer();
  res.writeHead(200, {
    'Content-Type': upstream.headers.get('content-type') || 'audio/mpeg'
  });
  res.end(Buffer.from(arrayBuf));
}

const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url || '/', `http://localhost:${PORT}`);
    if (req.method === 'GET' && url.pathname === '/api/music/capabilities') {
      const provider = url.searchParams.get('provider') || 'ELEVENLABS_MUSIC';
      return sendJson(res, 200, {
        provider,
        maxDurationSec: provider === 'ELEVENLABS_MUSIC' ? 300 : 190,
        supportsVocals: provider === 'ELEVENLABS_MUSIC',
        supportsAudioToAudio: true,
        supportsInpaintSegment: true,
        supportsExtend: true,
        supportsStemSeparation: false
      });
    }
    if (req.method === 'POST' && url.pathname === '/api/music/generate') {
      return await handleGenerate(req, res);
    }
    if (req.method === 'POST' && url.pathname === '/api/music/edit') {
      return await handleEdit(req, res);
    }
    sendJson(res, 404, { error: 'Not found' });
  } catch (e) {
    sendJson(res, 500, { error: e?.message || 'Internal proxy error' });
  }
});

server.listen(PORT, () => {
  console.log(`Midad Studio Music Proxy listening on :${PORT}`);
});
