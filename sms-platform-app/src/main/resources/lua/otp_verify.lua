local v = redis.call('GET', KEYS[1])
if not v then
  return {0, 0}
end
local data = cjson.decode(v)
local max = tonumber(ARGV[2])
if tonumber(data.attempts) >= max then
  redis.call('DEL', KEYS[1])
  return {-1, 0}
end
if data.codeHash == ARGV[1] then
  redis.call('DEL', KEYS[1])
  return {1, 0}
end
data.attempts = tonumber(data.attempts) + 1
if data.attempts >= max then
  redis.call('DEL', KEYS[1])
  return {-1, 0}
end
redis.call('SET', KEYS[1], cjson.encode(data), 'KEEPTTL')
return {-2, data.attempts}
