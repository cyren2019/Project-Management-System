FROM postgres:16-alpine

RUN apk add --no-cache rclone tzdata

COPY backup.sh /usr/local/bin/backup.sh
COPY restore.sh /usr/local/bin/restore.sh
COPY crontab /etc/crontabs/root

RUN chmod +x /usr/local/bin/backup.sh /usr/local/bin/restore.sh

CMD ["crond", "-f", "-l", "2"]
