#!/usr/bin/env python3
import json
import os
import time
from urllib.error import URLError
from urllib.parse import urlencode
from smoke_test import call, require

with open(os.environ['SMOKE_RESULT_FILE']) as source:
    expected = json.load(source)
for attempt in range(60):
    try:
        require(call('/actuator/health')['status'] == 'UP', 'App not ready')
        break
    except (URLError, OSError, AssertionError):
        if attempt == 59:
            raise
        time.sleep(2)
image = call('/api/images/' + str(expected['image']['id']))
require(image['imageId'] == expected['image']['imageId'], 'Image missing after restart')
deployment = expected['deployment']
rows = call('/api/deployments/service?' + urlencode({'name': deployment['serviceName']}))['content']
require(any(row['id'] == deployment['id'] and row['imageVersionId'] == image['id'] for row in rows), 'Deployment missing after restart')
print('PASS: image and deployment persisted across application restart')
