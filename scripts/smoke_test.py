#!/usr/bin/env python3
"""Exercise a running tracker against real Docker and PostgreSQL; appends test records."""
import json
import os
import time
import uuid
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode

BASE = os.environ.get('TRACKER_URL', 'http://127.0.0.1:8080').rstrip('/')
IMAGE = os.environ.get('SMOKE_IMAGE', 'alpine:3.22')
checks = 0


def call(path, expected=200, body=None):
    global checks
    data = None if body is None else json.dumps(body).encode()
    req = Request(BASE + path, data=data, headers={'Content-Type': 'application/json'})
    try:
        response = urlopen(req, timeout=330)
    except HTTPError as exc:
        response = exc
    with response:
        raw = response.read()
        if response.status != expected:
            raise AssertionError(f'{path}: expected {expected}, got {response.status}: {raw[:600]!r}')
        payload = json.loads(raw)
    checks += 1
    return payload


def require(condition, message):
    if not condition:
        raise AssertionError(message)


def main():
    for attempt in range(60):
        try:
            health = call('/actuator/health')
            require(health['status'] == 'UP', 'Application not UP')
            break
        except (URLError, OSError, AssertionError):
            if attempt == 59:
                raise
            time.sleep(2)
    require(call('/api/docker/health')['status'] == 'CONNECTED', 'Docker not connected')
    require('paths' in call('/v3/api-docs'), 'Missing OpenAPI paths')
    call('/api/images/log', 400, {'imageName': ''})
    call('/api/images/log', 400, {'imageName': 'invalid image'})
    call('/api/images/search', 400)
    call('/api/images/not-a-number', 400)
    image = call('/api/images/log', 201, {'imageName': IMAGE})
    image_id = image['id']
    require(image['imageId'].startswith('sha256:'), 'No immutable image ID')
    require(image['repoDigest'] and '@sha256:' in image['repoDigest'], 'No matching registry digest')
    require(image['versionType'] == 'REPO_DIGEST' and image['version'] == image['repoDigest'], 'Incorrect version')
    require(call(f'/api/images/{image_id}')['imageId'] == image['imageId'], 'Metadata not retrieved')
    pinned = call('/api/images/log', 201, {'imageName': image['repoDigest']})
    require(pinned['imageId'] == image['imageId'], 'Pinned pull resolved a different image')
    require(pinned['repoDigest'].split('@')[1] == image['repoDigest'].split('@')[1], 'Pinned digest mismatch')
    def contains(path, record_id):
        require(any(row['id'] == record_id for row in call(path)['content']), f'Record missing from {path}')
    contains('/api/images?size=10', image_id)
    contains('/api/images/search?' + urlencode({'name': image['imageName'], 'size': 10}), image_id)
    call('/api/images/9223372036854775807', 404)
    suffix = uuid.uuid4().hex[:12]
    deployment = {'deploymentId': 'smoke-' + suffix, 'serviceName': 'smoke-' + suffix,
                  'environment': 'test-' + suffix, 'imageVersionId': image_id, 'status': 'success'}
    call('/api/deployments', 400, dict(deployment, status='UNKNOWN'))
    call('/api/deployments', 404, dict(deployment, imageVersionId=9223372036854775807))
    saved = call('/api/deployments', 201, deployment)
    require(saved['imageVersionId'] == image_id and saved['status'] == 'SUCCESS', 'Invalid deployment relationship/status')
    require(saved['imageDigest'] == image['repoDigest'], 'Deployment digest mismatch')
    call('/api/deployments', 409, deployment)
    contains('/api/deployments?size=10', saved['id'])
    contains('/api/deployments/service?' + urlencode({'name': deployment['serviceName'].upper()}), saved['id'])
    contains('/api/deployments/environment?' + urlencode({'name': deployment['environment']}), saved['id'])
    contains(f'/api/deployments/image-version/{image_id}', saved['id'])
    require(len(call('/api/deployments?size=1')['content']) == 1, 'Pagination not applied')
    print(f'PASS: {checks} HTTP responses and metadata assertions; image ID={image_id}, deployment ID={saved["id"]}')
    result_file = os.environ.get('SMOKE_RESULT_FILE')
    if result_file:
        with open(result_file, 'w') as output:
            json.dump({'image': image, 'deployment': saved}, output)


if __name__ == '__main__':
    main()
