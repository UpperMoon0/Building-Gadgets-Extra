package com.nstut.buildinggadgetsextra.common;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** Only direct regular files; never follows user-created links or opens NBT while browsing. */
public final class TemplateLibrary {
    private TemplateLibrary() {}

    public static List<Path> page(Path root,String search,int page,int size) throws IOException {
        if (page<0 || page>4095 || size<1 || size>64) throw new IllegalArgumentException("Page out of bounds");
        Files.createDirectories(root);
        if (Files.isSymbolicLink(root)) throw new IOException("Linked library");
        boolean starred=search.startsWith("*");
        String filter=search.substring(starred?1:0).trim().toLowerCase(Locale.ROOT);
        int offset=page*size;
        Comparator<Path> order=Comparator.comparing((Path p)->p.getFileName().toString(),String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Path::toString);
        // Keep a bounded prefix so paging is stable even when the filesystem changes enumeration order.
        PriorityQueue<Path> result=new PriorityQueue<>(order.reversed());
        try(Stream<Path> files=Files.list(root)) {
            files.filter(path->{
                String name=path.getFileName().toString().toLowerCase(Locale.ROOT);
                return name.endsWith(".nbt") && name.contains(filter) && StructureFileName.isValid(name)
                        && Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)
                        && (!starred || favorite(path));
            }).forEach(path->{
                result.add(path);
                if (result.size()>offset+size+1) result.remove();
            });
        }
        List<Path> visible=new ArrayList<>();
        while(result.size()>offset) visible.add(result.remove());
        Collections.reverse(visible);
        return visible;
    }

    private static Path marker(Path file) {
        return file.resolveSibling(file.getFileName()+".bge-favorite");
    }

    public static boolean favorite(Path file) {
        return Files.isRegularFile(marker(file),LinkOption.NOFOLLOW_LINKS);
    }

    public static void toggleFavorite(Path root, Path file) throws IOException {
        Path flag=marker(checked(root,file));
        if (!Files.exists(flag,LinkOption.NOFOLLOW_LINKS)) {
            Files.createFile(flag);
        } else if (Files.isRegularFile(flag,LinkOption.NOFOLLOW_LINKS) && Files.size(flag)==0) {
            Files.delete(flag);
        } else {
            throw new IOException("Invalid favorite marker");
        }
    }

    public static Path checked(Path root,Path file) throws IOException {
        Path base=root.toAbsolutePath().normalize();
        Path target=file.toAbsolutePath().normalize();
        String name=target.getFileName().toString();
        if (!base.equals(target.getParent()) || Files.isSymbolicLink(base)
                || !Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS)
                || !StructureFileName.isValid(name) || !name.toLowerCase(Locale.ROOT).endsWith(".nbt")
                || !target.toRealPath().getParent().equals(base.toRealPath()))
            throw new IOException("Invalid library file");
        return target;
    }
}
