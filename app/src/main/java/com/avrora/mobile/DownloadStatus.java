package com.avrora.mobile;

/** Android DownloadManager reason codes, separated from UI for deterministic tests. */
final class DownloadStatus {
    private DownloadStatus(){}
    static String paused(int reason){
        switch(reason){
            case 1:return "Ожидает повторной попытки";
            case 2:return "Нет подключения к сети";
            case 3:return "Ожидает Wi-Fi";
            default:return "Приостановлено системой";
        }
    }
    static String failed(int reason){
        switch(reason){
            case 1001:return "Ошибка записи файла";
            case 1002:return "Необработанный ответ сервера";
            case 1004:return "Ошибка передачи данных";
            case 1005:return "Слишком много перенаправлений";
            case 1006:return "Недостаточно места";
            case 1007:return "Хранилище недоступно";
            case 1008:return "Сервер не поддерживает возобновление";
            case 1009:return "Файл уже существует";
            case 401:case 403:return "Сервер отказал в доступе";
            case 404:case 410:return "Файл недоступен на сервере";
            case 429:return "Слишком много запросов";
            default:
                return reason>=400&&reason<=599?"Ошибка сервера · HTTP "+reason:"Ошибка загрузки";
        }
    }
    static int percent(long bytes,long total){
        if(total<=0||bytes<=0)return 0;
        if(bytes>=total)return 100;
        return (int)(bytes*100.0/total);
    }
}
