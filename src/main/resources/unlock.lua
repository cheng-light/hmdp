-- 锁的 value 是线程标识，只有标识一致才允许删除
if (redis.call('get', KEYS[1]) == ARGV[1]) then
    return redis.call('del', KEYS[1])
end
return 0
