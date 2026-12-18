package com.campusslot.repository;

import java.util.function.Supplier;

/** Runs a unit of work so that all of its writes are stored together or not at all. */
public interface TransactionRunner {

    <T> T inTransaction(Supplier<T> work);
}
