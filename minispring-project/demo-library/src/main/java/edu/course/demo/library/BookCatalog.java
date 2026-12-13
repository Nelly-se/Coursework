package edu.course.demo.library;

import java.util.LinkedHashMap;
import java.util.Map;

/** 内存图书目录：bookId → Book。 */
public class BookCatalog {

    private final Map<String, Book> books = new LinkedHashMap<>();

    public void add(Book book) {
        if (book == null) {
            throw new IllegalArgumentException("book 不能为 null");
        }
        String id = book.getBookId();
        if (books.containsKey(id)) {
            throw new IllegalStateException("图书已存在: " + id);
        }
        books.put(id, book);
    }

    public Book getRequired(String bookId) {
        Book book = books.get(bookId);
        if (book == null) {
            throw new IllegalStateException("图书不存在: " + bookId);
        }
        return book;
    }

    public int size() {
        return books.size();
    }
}
