package io.hammerhall.springweb.core.auc;

/**
 * Хранилище снимков каталога: снимки лотов студии ({@link PhotoStudio}) по линии связи. Ответ идёт не сразу
 * ({@link Gate}): сведения и байты в нём — такие, какими они были, когда хранилище их прочло. Пока ответ в пути,
 * фотограф может загрузить в студию новый снимок того же лота.
 */
public final class PhotoVault {

    private final PhotoStudio studio;
    private final Gate gate;

    public PhotoVault(PhotoStudio studio, Gate gate) {
        this.studio = studio;
        this.gate = gate;
    }

    /** Сведения о снимке лота: тип, размер, версия; байтов не читает. Нет снимка — {@link PhotoNotFound}. */
    public PhotoStudio.LotPhoto photo(int lot) {
        PhotoStudio.LotPhoto photo = studio.lotPhoto(lot);
        gate.pass();
        return photo;
    }

    /**
     * До {@code length} байт того снимка, который лежит в хранилище сейчас, с позиции {@code offset}. За концом
     * снимка — сколько есть. Нет снимка — {@link PhotoNotFound}.
     */
    public byte[] read(int lot, long offset, int length) {
        byte[] bytes = studio.readLotPhoto(lot, offset, length);
        gate.pass();
        return bytes;
    }
}
