import { randomBytes } from 'node:crypto'
import { readFileSync, writeFileSync, existsSync, mkdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { parseEnv } from 'node:util'

process.chdir(fileURLToPath(new URL('..', import.meta.url)))
const native = process.argv[2] === '--native'
if (process.argv.length > (native ? 3 : 2)) throw new Error('Usage: node scripts/init-dev.mjs [--native]')

if (!existsSync('.env')) {
  let config = readFileSync('.env.example', 'utf8')
  for (const key of ['MYSQL_PASSWORD', 'MYSQL_ROOT_PASSWORD', 'APP_JWT_SECRET', 'APP_FILE_ACCESS_TICKET_SECRET']) {
    config = config.replace(new RegExp('^' + key + '=$', 'm'), key + '=Sd9_' + randomBytes(32).toString('hex'))
  }
  if (native) config = config.replace('MYSQL_PORT=3307', 'MYSQL_PORT=3306')
  writeFileSync('.env', config, { flag: 'wx', mode: 0o600 })
  console.log('已生成独立开发配置 .env，请勿提交或转发。')
} else {
  console.log('已保留现有 .env，未覆盖本地配置。')
}

if (native) {
  const env = parseEnv(readFileSync('.env', 'utf8'))
  const { MYSQL_USERNAME: user, MYSQL_PASSWORD: password } = env
  if (!/^[a-zA-Z][a-zA-Z0-9_]{0,31}$/.test(user ?? '') || user.toLowerCase() === 'root' ||
      !/^[A-Za-z0-9_-]{16,128}$/.test(password ?? '')) {
    throw new Error('自动生成 SQL 仅支持本地开发账号和简单字符集的随机密码。已有账号请直接使用 .env。')
  }
  mkdirSync('.local', { recursive: true, mode: 0o700 })
  const sql = `-- Only for a fresh, local MySQL 8 instance. Stop on the first error.
CREATE DATABASE six_degress CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER '${user}'@'localhost' IDENTIFIED BY '${password}';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, INDEX, ALTER, REFERENCES ON six_degress.* TO '${user}'@'localhost';
`
  const file = '.local/bootstrap.sql'
  if (!existsSync(file)) writeFileSync(file, sql, { flag: 'wx', mode: 0o600 })
  if (readFileSync(file, 'utf8') !== sql) throw new Error('本地 SQL 与配置不一致，请核对已有文件。')
  console.log('新库初始化文件 .local/bootstrap.sql 含本机密码，仅交给本机管理员执行一次。')
}
